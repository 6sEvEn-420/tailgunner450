package com.tailgunner450.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.ContextWrapper;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.hardware.display.VirtualDisplayConfig;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;
import android.util.Xml;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;
import android.view.Surface;

import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The privileged half of TailGunner. Shizuku starts this class in a separate process running
 * as the shell user (ADB mode) or root. It only does the few things a normal app cannot:
 *
 *  - create a hidden, trusted virtual display that other apps (Google Maps) can draw on
 *  - bring Google Maps to that display or back to the phone's panel (fixed command, no free-form args)
 *  - switch the physical phone panel off while the CPU stays awake (Ride Lock)
 *  - inject a tiny allow-list of key events: answer call, end call, wake, sleep
 *  - tap one fixed spot on the hidden display (Google Maps' compass button) so the 3D heading-up
 *    live view is restored when Maps slips into its 2D north-up view
 *  - pinch-zoom Google Maps on the hidden display with an injected two-finger gesture
 *  - flip the phone's system night mode while a ride runs (Google Maps' "Automatic" colour scheme
 *    follows it), restoring the rider's own setting on release
 *
 * System settings touched here (night mode, Google Maps' PiP app-op) are journalled before they are
 * changed, so a helper that is killed mid-ride restores them on its next start. Every external
 * command is run as an argument array (never through a shell) and has a timeout.
 */
public class PrivilegedService extends IDashPrivileged.Stub {
    private static final String TAG = "TailGunnerPrivileged";
    private static final String MAPS = "com.google.android.apps.maps";
    private static final String MAPS_ACTIVITY = MAPS + "/com.google.android.maps.MapsActivity";
    // Plain flattened Android launcher component pkg/activity only (no spaces, shell syntax or
    // extra arguments). The component is the rider's own user-picked quick-launch app.
    private static final Pattern COMPONENT_NAME = Pattern.compile("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+");

    // Fixed pinch geometry on the 2400x1140 (1.5x supersampled) hidden display: the pinch spot,
    // finger travel and the 0..VH bounds check come from ProjectionGeometry.ZOOM_* (compile-time
    // constants, unit-tested there), centred on the cropped map area with both fingers clear of the
    // display edges (885 -/+ 225 is inside 0..1140).
    private static final int ZOOM_STEPS = 18;
    private static final long ZOOM_STEP_MS = 16;

    private static final int NIGHT_UNSET = -2;
    private static final long EXEC_TIMEOUT_MS = 5000;
    private static final long LAYERS_FAST_TIMEOUT_MS = 9000;
    /** Result the accessibility shortcut returns when it saw no usable Google Maps window in time. */
    private static final String LAYERS_SHORTCUT_TIMEOUT = "error: timed out waiting for Google Maps";

    private static final String JOURNAL_DIR = "/data/local/tmp";
    private static final String NIGHT_JOURNAL = JOURNAL_DIR + "/tailgunner450.night";
    private static final String PIP_JOURNAL = JOURNAL_DIR + "/tailgunner450.pip";
    private static final String LAYERS_JOURNAL = JOURNAL_DIR + "/tailgunner450.layers";
    private static final String LAYERS_UI = JOURNAL_DIR + "/tailgunner450.layers.ui.xml";
    /** Breadcrumb (wall clock, survives a framework restart): last hidden-display create/release. */
    private static final String DISPLAY_JOURNAL = JOURNAL_DIR + "/tailgunner450.display";
    /** Pause around releasing the hidden display so SurfaceFlinger's offloaded composition settles. */
    private static final long DISPLAY_SETTLE_MS = 200L;

    private static final Pattern DISPLAY_ID = Pattern.compile("displayId=(\\d+)");
    /** Section header in `dumpsys window displays`, e.g. "Display: mDisplayId=0 rootTaskId=1". */
    private static final Pattern DISPLAY_HEADER = Pattern.compile("^\\s*Display:\\s*mDisplayId=(\\d+)");
    private static final Pattern MAPS_TASK = Pattern.compile("taskId=(\\d+): com\\.google\\.android\\.apps\\.maps/");
    private static final Pattern PIP_VALUE = Pattern.compile("PICTURE_IN_PICTURE: (\\w+)");
    private static final Pattern SAFE_VALUE = Pattern.compile("[A-Za-z_]+");
    private static final Pattern PROCESS_TOKEN = Pattern.compile("\\d+:\\d+");
    private static final Pattern MAPS_PROCESS = Pattern.compile("ProcessRecord\\{[0-9a-fA-F]+ (\\d+):com\\.google\\.android\\.apps\\.maps/");
    private static final Pattern START_SEQ = Pattern.compile("\\bstartSeq=(\\d+)");
    private static final Pattern BOUNDS = Pattern.compile("\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]");

    private final AtomicBoolean layersBusy = new AtomicBoolean(false);
    private volatile boolean layersAbort;
    private final Object automationLock = new Object();
    private volatile IMapsLayersAutomation layersAutomation;
    private volatile IBinder layersAutomationBinder;
    // One death recipient per registered binder (guarded by automationLock): a death notice for a
    // binder we already replaced must not clear the replacement.
    private IBinder.DeathRecipient layersAutomationDeath;

    private volatile VirtualDisplay display;
    private volatile int displayWidth;
    private volatile int displayHeight;
    private final Panel panel = new Panel();
    private String pipPrevious;
    private int nightModeBefore = NIGHT_UNSET;

    public PrivilegedService() {
        if (Looper.myLooper() == null) {
            try {
                Looper.prepare();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void destroy() {
        shutdown();
    }

    /**
     * Stops the helper process, first giving an in-flight Layers-menu check a moment to put Maps
     * back and abort its remaining taps (so ending a ride mid-check does not strand the menu).
     */
    private void shutdown() {
        abortLayers();
        awaitLayersStopped(2500);
        cleanup();
        System.exit(0);
    }

    @Override
    public void setClient(IBinder client) {
        // A previous helper may have been killed after changing a system setting; put it back first.
        recoverJournal();
        try {
            client.linkToDeath(() -> {
                Log.w(TAG, "app process died: restoring phone");
                shutdown();
            }, 0);
        } catch (Exception e) {
            Log.e(TAG, "linkToDeath", e);
        }
    }

    @Override
    // The flags deliberately include hidden system bits (TRUSTED 1 << 10 and OWN_FOCUS 1 << 14)
    // that Lint's public-constant check does not know about; the config builder path above is the
    // normal route and this API call is only the last-resort fallback.
    @SuppressLint("WrongConstant")
    public synchronized int createDisplay(Surface surface, int width, int height, int dpi, float refreshHz) {
        try {
            if (display != null) {
                display.release();
                display = null;
                // Give the old display's offloaded composition a moment before a new one replaces it.
                SystemClock.sleep(DISPLAY_SETTLE_MS);
            }
            if (surface == null || width <= 0 || height <= 0) return -1;
            DisplayManager dm = newDisplayManager(shellContext());
            int base = DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC
                    | DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
                    | (1 << 10); // VIRTUAL_DISPLAY_FLAG_TRUSTED (hidden): lets other apps' activities run here
            // PRIVATE + default display group is the one that survives the phone locking on
            // Android 17: a private non-mirror display in the default group is NEVER_BLANK
            // (VirtualDisplayAdapter.isNeverBlank), so DisplayManagerService skips it in the
            // display-group power request and it never receives the phone's DOZE/OFF policy.
            // PUBLIC displays share the phone's group and are powered OFF while it dozes:
            // SurfaceFlinger freezes their frames (0 bytes changed in 6 s) and WindowManager
            // marks them non-interactive, which is why the old build's Maps view froze and
            // injected stick touches vanished. OWN_DISPLAY_GROUP must NOT be set here:
            // separate_timeouts sends such displays back to the primary group, which also
            // clears NEVER_BLANK. TRUSTED lets Maps' activity show on it; OWN_FOCUS lets it
            // keep its own focus and touch mode. Fallbacks keep the earlier public flags if a
            // future build rejects the private path.
            int noPublic = base & ~DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC;
            int[] tries = {
                    noPublic | (1 << 14),
                    noPublic,
                    base | (1 << 11) | (1 << 12) | (1 << 14),
                    base | (1 << 11) | (1 << 12),
                    base
            };
            int usedFlags = 0;
            for (int flags : tries) {
                try {
                    VirtualDisplayConfig cfg = new VirtualDisplayConfig.Builder("tailgunner-450", width, height, dpi)
                            .setFlags(flags)
                            .setSurface(surface)
                            .setRequestedRefreshRate(refreshHz)
                            .build();
                    display = dm.createVirtualDisplay(cfg, null, null);
                    if (display != null) {
                        usedFlags = flags;
                        break;
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "createVirtualDisplay flags=0x" + Integer.toHexString(flags) + ": " + t);
                    display = null;
                }
            }
            if (display == null) {
                // Last resort: the long-standing API; the display still works, just without the refresh cap.
                display = dm.createVirtualDisplay("tailgunner-450", width, height, dpi, surface, base);
                usedFlags = base;
            }
            int id = display.getDisplay().getDisplayId();
            displayWidth = width;
            displayHeight = height;
            Log.i(TAG, "hidden display created: id=" + id + " " + width + "x" + height + "@" + refreshHz
                    + "Hz flags=0x" + Integer.toHexString(usedFlags) + " dpi=" + dpi);
            writeJournal(DISPLAY_JOURNAL, "created id=" + id + " at " + System.currentTimeMillis());
            return id;
        } catch (Throwable t) {
            Log.e(TAG, "createDisplay", t);
            return -1;
        }
    }

    /** True when the id names the phone panel or the hidden display this helper created. */
    private boolean isKnownDisplay(int displayId) {
        if (displayId == 0) return true;
        VirtualDisplay d = display;
        return d != null && d.getDisplay() != null && displayId == d.getDisplay().getDisplayId();
    }

    @Override
    public synchronized boolean launchMaps(int displayId) {
        // Hidden display only: display 0 is the phone panel, and the app must never open Google
        // Maps in front of the rider. Fixed command: the caller cannot inject arguments or choose
        // another package. PiP is left alone until moveTask actually hands Maps to the display.
        if (displayId == 0 || !isKnownDisplay(displayId)) return false;
        String r = exec("am", "start", "--display", String.valueOf(displayId),
                "-a", "android.intent.action.MAIN",
                "-c", "android.intent.category.LAUNCHER",
                "-f", "0x10200000",
                "-n", MAPS_ACTIVITY);
        return !failed(r);
    }

    @Override
    public boolean mapsOnPhoneForeground() {
        return mapsInPhoneForeground();
    }

    @Override
    public synchronized boolean launchActivity(String component) {
        if (component == null || component.length() > 300
                || !COMPONENT_NAME.matcher(component).matches()) return false;
        // Fixed explicit-component launch; component is one validated argument, never shell-expanded.
        String r = exec("am", "start",
                "-n", component,
                "-f", "0x10200000");
        return !failed(r);
    }

    @Override
    public synchronized String mapsTask() {
        String out = exec("am", "stack", "list");
        int displayId = -1;
        for (String line : out.split("\n")) {
            Matcher d = DISPLAY_ID.matcher(line);
            if (d.find()) {
                try {
                    displayId = Integer.parseInt(d.group(1));
                } catch (Exception ignored) {
                }
            }
            if (!line.contains("taskId=")) continue;
            Matcher t = MAPS_TASK.matcher(line);
            if (t.find() && displayId >= 0) return t.group(1) + " " + displayId;
        }
        return "";
    }

    @Override
    public synchronized String moveTask(int taskId, int displayId) {
        if (taskId <= 0 || !isKnownDisplay(displayId)) return "error: display not allowed";
        String r = moveTaskRaw(taskId, displayId);
        if (displayId != 0) blockPip();
        else restorePip(); // back on the phone: the rider's own PiP setting applies again
        return r;
    }

    private static String moveTaskRaw(int taskId, int displayId) {
        return exec("am", "display", "move-stack", String.valueOf(taskId), String.valueOf(displayId));
    }

    @Override
    public void setLayersAutomation(IBinder automation) {
        IBinder old;
        IBinder.DeathRecipient oldDeath;
        synchronized (automationLock) {
            if (layersAutomationBinder == automation) return;
            old = layersAutomationBinder;
            oldDeath = layersAutomationDeath;
            layersAutomation = null;
            layersAutomationBinder = null;
            layersAutomationDeath = null;
            if (automation != null) {
                final IBinder watched = automation;
                IBinder.DeathRecipient death = new IBinder.DeathRecipient() {
                    @Override
                    public void binderDied() {
                        synchronized (automationLock) {
                            if (layersAutomationBinder != watched) return;
                            layersAutomation = null;
                            layersAutomationBinder = null;
                            layersAutomationDeath = null;
                        }
                        Log.i(TAG, "maps layers: accessibility shortcut disconnected");
                    }
                };
                try {
                    automation.linkToDeath(death, 0);
                    layersAutomationBinder = automation;
                    layersAutomationDeath = death;
                    layersAutomation = IMapsLayersAutomation.Stub.asInterface(automation);
                } catch (RemoteException e) {
                    Log.w(TAG, "maps layers: could not watch shortcut binder: " + e);
                }
            }
        }
        if (old != null && oldDeath != null) {
            try {
                old.unlinkToDeath(oldDeath, 0);
            } catch (Exception ignored) {
            }
        }
        Log.i(TAG, "maps layers: accessibility shortcut " + (layersAutomation != null ? "available" : "off"));
    }

    /** The live app-process shortcut, or null when the rider has not enabled it. */
    private IMapsLayersAutomation layersAutomation() {
        synchronized (automationLock) {
            IMapsLayersAutomation a = layersAutomation;
            IBinder b = layersAutomationBinder;
            if (a == null || b == null) return null;
            try {
                if (!b.isBinderAlive()) {
                    layersAutomation = null;
                    layersAutomationBinder = null;
                    layersAutomationDeath = null;
                    return null;
                }
            } catch (Throwable t) {
                return null;
            }
            return a;
        }
    }

    /**
     * Google Maps' Layers menu has two toggles the projected navigation should have on: "Traffic"
     * (live traffic colours) and "Raised buildings" (3D buildings). Traffic is remembered by Maps,
     * but "Raised buildings" only lasts for the life of the Maps process (a fresh Maps process
     * starts with it off), and both toggles are only reachable from Maps' normal browse screen -
     * not while navigating. So, once per Maps process, and only when the rider already has Maps
     * in the foreground on the phone (this never opens Maps), this reads the Layers menu through
     * the app-process Maps Layers accessibility shortcut when one is registered, switches on
     * whatever is off, reads it back to confirm, closes the menu and remembers the Maps process
     * token. The shortcut binder is the only UI path the app uses; the uiautomator routine below
     * remains only for a caller without a binder, and RideService never makes that call. Later
     * rides with the same Maps process return immediately without touching the phone screen. If
     * Maps is not in front, is already navigating (no Layers button) or anything is unexpected,
     * it changes nothing and says so.
     */
    @Override
    public String ensureMapsLayers() {
        if (!layersBusy.compareAndSet(false, true)) return "busy";
        layersAbort = false;
        try {
            String token = mapsProcessToken();
            if (token.length() > 0 && token.equals(readJournal(LAYERS_JOURNAL))) {
                Log.i(TAG, "maps layers: already on for this Google Maps session (" + token + ")");
                return "already on";
            }
            if (layersAbort) return cancelled(null, false);
            // Never launch Maps here: the check only runs on a Maps window the rider opened.
            if (!mapsInPhoneForeground()) return "not in front";
            if (token.length() == 0) return "error: Google Maps is not running";
            if (layersAbort) return cancelled(null, false);

            // Fast path: when the Maps-only accessibility shortcut is enabled, the app process
            // reads the node tree and clicks in-process (no uiautomator/input processes, no fixed
            // multi-second sleeps). It closes the menu before returning for any status except
            // "unavailable", which means no job started, so only that case falls through.
            IMapsLayersAutomation automation = layersAutomation();
            if (automation != null) {
                long fastStart = SystemClock.uptimeMillis();
                String fast;
                try {
                    fast = automation.runLayers(LAYERS_FAST_TIMEOUT_MS);
                } catch (Throwable t) {
                    Log.w(TAG, "maps layers: shortcut call failed: " + t);
                    fast = "error: shortcut call failed";
                }
                if (fast == null) fast = "error: shortcut returned nothing";
                Log.i(TAG, "maps layers: shortcut -> " + fast + " ("
                        + (SystemClock.uptimeMillis() - fastStart) + " ms)");
                if (layersAbort || "cancelled".equals(fast)) {
                    Log.i(TAG, "maps layers: ride ended while checking; stopped early");
                    return "cancelled";
                }
                if (fast.startsWith("ok:")) {
                    String msg = fast.substring(3);
                    if (PROCESS_TOKEN.matcher(token).matches()) writeJournal(LAYERS_JOURNAL, token);
                    Log.i(TAG, "maps layers: " + msg + " (Maps session " + token + ")");
                    return msg;
                }
                if (LAYERS_SHORTCUT_TIMEOUT.equals(fast) && !layersAbort) {
                    // The shortcut's job has already put Maps back and finished before it reports
                    // a timeout. It is the only code allowed to touch Maps' UI when enabled, so
                    // report the timeout rather than retrying with blind coordinate taps.
                    Log.i(TAG, "maps layers: shortcut timed out; leaving Maps as it is");
                    return fast;
                }
                // Enabled shortcut is the only UI path: never fall back to uiautomator coordinate
                // taps, which could land on a screen the rider has changed in the meantime.
                Log.i(TAG, "maps layers: " + fast + "; leaving Maps as it is");
                return fast;
            }
            // Still only work on a Maps window the rider has in front: bail if they left Maps
            // while the shortcut ran. The browse screen is already up, so no cold-start wait.
            if (!mapsInPhoneForeground()) return "not in front";
            if (!pause(900)) return cancelled(null, false); // let the browse screen finish drawing
            List<UiNode> ui = dumpUiRetry();
            if (layersAbort) return cancelled(null, false);
            if (ui == null) {
                Log.i(TAG, "maps layers: Maps is not on its browse screen (navigating?); left unchanged");
                return "not browsing";
            }
            UiNode layers = findNode(ui, "Layers", false);
            if (layers == null) {
                Log.i(TAG, "maps layers: no Layers button (Maps may be navigating); left unchanged");
                return "not browsing";
            }
            // Occasionally the first tap on a freshly launched Maps is swallowed by a transition;
            // if the Layers menu did not appear but the button is still there, try once more.
            UiNode traffic = null, buildings = null, close = null;
            boolean menuOpen = false;
            for (int attempt = 0; attempt < 2 && traffic == null && buildings == null; attempt++) {
                if (layersAbort) return cancelled(close, menuOpen);
                if (!tapPhone(layers)) return "error: could not open Layers";
                menuOpen = true;
                if (!pause(1300)) return cancelled(close, menuOpen);
                ui = dumpUiRetry();
                if (layersAbort) return cancelled(close, menuOpen);
                if (ui == null) return "error: Layers menu not readable";
                traffic = findNode(ui, "Traffic", true);
                buildings = findNode(ui, "Raised buildings", true);
                close = findNode(ui, "Close menu", false);
                menuOpen = close != null;
                if (traffic != null || buildings != null) break;
                UiNode again = findNode(ui, "Layers", false);
                if (again == null || close != null) break;
                layers = again;
            }
            if (traffic == null && buildings == null) {
                if (close != null) tapPhone(close);
                Log.i(TAG, "maps layers: Layers toggles not found after opening the menu");
                return "error: Layers toggles not found";
            }
            boolean trafficWas = traffic != null && traffic.checked;
            boolean buildingsWas = buildings != null && buildings.checked;
            boolean trafficTapped = false, buildingsTapped = false;
            if (traffic != null && !traffic.checked) {
                if (layersAbort) return cancelled(close, menuOpen);
                if (!tapPhone(traffic)) return "error: could not tap Traffic";
                trafficTapped = true;
                if (!pause(900)) return cancelled(close, menuOpen);
            }
            if (buildings != null && !buildings.checked) {
                if (layersAbort) return cancelled(close, menuOpen);
                if (!tapPhone(buildings)) return "error: could not tap Raised buildings";
                buildingsTapped = true;
                if (!pause(900)) return cancelled(close, menuOpen);
            }
            // Read the menu back before trusting the taps.
            if (!pause(400)) return cancelled(close, menuOpen);
            List<UiNode> after = dumpUiRetry();
            if (layersAbort) return cancelled(close, menuOpen);
            boolean trafficOn = false, buildingsOn = false;
            if (after != null) {
                UiNode t2 = findNode(after, "Traffic", true);
                UiNode b2 = findNode(after, "Raised buildings", true);
                UiNode c2 = findNode(after, "Close menu", false);
                trafficOn = t2 != null && t2.checked;
                buildingsOn = b2 != null && b2.checked;
                if (c2 != null) close = c2;
            }
            if (close != null) {
                if (tapPhone(close)) menuOpen = false;
                pause(350);
            }
            if (layersAbort) return cancelled(close, menuOpen);
            if (!trafficOn || !buildingsOn) {
                Log.w(TAG, "maps layers: could not confirm both layers (traffic=" + trafficOn
                        + ", raised buildings=" + buildingsOn + ")");
                return "error: could not confirm both layers";
            }
            if (PROCESS_TOKEN.matcher(token).matches()) writeJournal(LAYERS_JOURNAL, token);
            String msg = "Traffic " + (trafficTapped ? "switched on" : (trafficWas ? "already on" : "on"))
                    + ", Raised buildings " + (buildingsTapped ? "switched on" : (buildingsWas ? "already on" : "on"));
            Log.i(TAG, "maps layers: " + msg + " (Maps session " + token + ")");
            return msg;
        } catch (Throwable t) {
            Log.w(TAG, "maps layers", t);
            return "error: " + t;
        } finally {
            layersBusy.set(false);
        }
    }

    /** Sleeps in short slices; false as soon as release()/shutdown() asks the Layers check to stop. */
    private boolean pause(long ms) {
        long end = SystemClock.uptimeMillis() + ms;
        while (SystemClock.uptimeMillis() < end) {
            if (layersAbort) return false;
            SystemClock.sleep(Math.min(100, end - SystemClock.uptimeMillis()));
        }
        return !layersAbort;
    }

    /**
     * Puts Maps' Layers menu away if this check opened it, and reports the cancelled check. When
     * the menu was opened but its Close button has not been read yet, one Back closes the sheet.
     */
    private String cancelled(UiNode close, boolean menuOpen) {
        if (close != null) {
            tapPhone(close);
            SystemClock.sleep(300);
        } else if (menuOpen) {
            exec("input", "keyevent", "4");
            SystemClock.sleep(300);
        }
        Log.i(TAG, "maps layers: ride ended while checking; stopped early");
        return "cancelled";
    }

    /**
     * "pid:startSeq" for the running Google Maps process, or "" when Maps is not running.
     * ActivityManager reports the process record (including its unique start sequence) through
     * dumpsys, which works for the helper's shell UID without reading another app's /proc entry.
     */
    private static String mapsProcessToken() {
        String out = exec("dumpsys", "activity", "processes", MAPS);
        Matcher rec = MAPS_PROCESS.matcher(out);
        if (!rec.find()) return "";
        String pid = rec.group(1);
        Matcher seq = START_SEQ.matcher(out.substring(rec.end()));
        if (!seq.find()) return "";
        return pid + ":" + seq.group(1);
    }

    /**
     * True when Google Maps is the focused window on the phone's own display (display 0). The
     * per-display dump repeats mCurrentFocus under each "Display: mDisplayId=N" section, so the
     * focus is read from the display 0 section only: a Maps running on the hidden display must
     * never count as the rider opening Maps on the phone.
     */
    private static boolean mapsInPhoneForeground() {
        String out = exec("dumpsys", "window", "displays");
        int display = -1;
        boolean sections = false;
        String focus = "";
        for (String line : out.split("\n")) {
            Matcher header = DISPLAY_HEADER.matcher(line);
            if (header.find()) {
                sections = true;
                try {
                    display = Integer.parseInt(header.group(1));
                } catch (Exception e) {
                    display = -1;
                }
                continue;
            }
            int i = line.indexOf("mCurrentFocus=");
            if (i < 0) continue;
            String v = line.substring(i + "mCurrentFocus=".length()).trim();
            if (!v.startsWith("Window{")) continue;
            // Older single-display dumps have no display sections at all; then the one focus line
            // is the phone's. With sections, only mDisplayId=0 counts.
            if (!sections || display == 0) focus = v;
        }
        return focus.contains(MAPS + "/") && focus.contains("MapsActivity");
    }

    /**
     * A UI dump with one retry: uiautomator occasionally gives up on a busy screen ("could not get
     * idle state"), and a freshly launched Maps can still be animating when the first dump starts.
     */
    private List<UiNode> dumpUiRetry() {
        List<UiNode> ui = dumpUi();
        if (ui == null && !layersAbort && pause(600)) ui = dumpUi();
        return ui;
    }

    /** One uiautomator dump of the phone screen, parsed into the nodes we might tap. */
    private static List<UiNode> dumpUi() {
        File f = new File(LAYERS_UI);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
        // Browse-mode dumps take ~2 s; a shorter timeout than the default keeps a Maps screen that
        // started navigating (uiautomator waits ~11 s for idle there) from stalling the hand-off.
        String r = exec(4000, "uiautomator", "dump", LAYERS_UI);
        if (failed(r) || !f.isFile()) return null;
        List<UiNode> nodes = new ArrayList<>();
        try (InputStream in = new FileInputStream(f)) {
            XmlPullParser p = Xml.newPullParser();
            p.setInput(in, "UTF-8");
            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && "node".equals(p.getName())) {
                    String desc = p.getAttributeValue(null, "content-desc");
                    String text = p.getAttributeValue(null, "text");
                    boolean checkable = "true".equals(p.getAttributeValue(null, "checkable"));
                    boolean checked = "true".equals(p.getAttributeValue(null, "checked"));
                    String bounds = p.getAttributeValue(null, "bounds");
                    if ((desc != null && !desc.isEmpty()) || (text != null && !text.isEmpty()) || checkable) {
                        Matcher m = BOUNDS.matcher(bounds == null ? "" : bounds);
                        if (m.matches()) {
                            int x1 = Integer.parseInt(m.group(1)), y1 = Integer.parseInt(m.group(2));
                            int x2 = Integer.parseInt(m.group(3)), y2 = Integer.parseInt(m.group(4));
                            nodes.add(new UiNode(desc == null ? "" : desc, text == null ? "" : text,
                                    checkable, checked, (x1 + x2) / 2, (y1 + y2) / 2));
                        }
                    }
                }
                ev = p.next();
            }
        } catch (Exception e) {
            Log.w(TAG, "maps layers: UI dump parse: " + e);
            return null;
        } finally {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        return nodes;
    }

    private static UiNode findNode(List<UiNode> nodes, String label, boolean checkableOnly) {
        for (UiNode n : nodes) {
            if (checkableOnly && !n.checkable) continue;
            if (label.equalsIgnoreCase(n.desc.trim()) || label.equalsIgnoreCase(n.text.trim())) return n;
        }
        return null;
    }

    private static boolean tapPhone(UiNode n) {
        if (n.x < 0 || n.y < 0 || n.x > 4000 || n.y > 4000) return false;
        String r = exec("input", "tap", String.valueOf(n.x), String.valueOf(n.y));
        boolean ok = !failed(r);
        Log.i(TAG, "maps layers: tap " + n.x + "," + n.y + " ("
                + (n.desc.isEmpty() ? n.text : n.desc) + "): " + (ok ? "ok" : r));
        return ok;
    }

    private static final class UiNode {
        final String desc, text;
        final boolean checkable, checked;
        final int x, y;

        UiNode(String desc, String text, boolean checkable, boolean checked, int x, int y) {
            this.desc = desc;
            this.text = text;
            this.checkable = checkable;
            this.checked = checked;
            this.x = x;
            this.y = y;
        }
    }

    /*
     * Picture-in-picture: leaving Maps mid-navigation normally shrinks it into a pinned PiP window,
     * which would stay tiny and never draw a map on the hidden display. Ignoring Maps' PiP app-op
     * during projection makes it expand full-screen and keeps it from re-entering PiP during the ride.
     * The original value is journalled and restored when projection ends or on the next helper start.
     */
    private synchronized void blockPip() {
        if (pipPrevious != null) return;
        Matcher m = PIP_VALUE.matcher(exec("appops", "get", MAPS, "PICTURE_IN_PICTURE"));
        String prev = m.find() ? m.group(1) : "default";
        if (!SAFE_VALUE.matcher(prev).matches()) prev = "default";
        pipPrevious = prev;
        writeJournal(PIP_JOURNAL, prev);
        exec("appops", "set", MAPS, "PICTURE_IN_PICTURE", "ignore");
    }

    private synchronized void restorePip() {
        if (pipPrevious == null) return;
        String prev = pipPrevious;
        pipPrevious = null;
        boolean ok = true;
        if (!"ignore".equals(prev)) {
            ok = !failed(exec("appops", "set", MAPS, "PICTURE_IN_PICTURE", prev));
        }
        if (ok) deleteJournal(PIP_JOURNAL);
    }

    @Override
    public boolean setPanel(boolean on) {
        return panel.set(on);
    }

    @Override
    public synchronized boolean key(int code) {
        // HEADSETHOOK (answer), ENDCALL (reject/end), WAKEUP, SLEEP only.
        if (code != 79 && code != 6 && code != 224 && code != 223) return false;
        String r = exec("input", "keyevent", String.valueOf(code));
        if (failed(r)) {
            Log.w(TAG, "key " + code + " failed: " + r);
            return false;
        }
        return true;
    }

    @Override
    public synchronized boolean tap(int displayId, int x, int y) {
        // Only our own hidden display, and only inside its bounds. No arbitrary display/shell access.
        try {
            VirtualDisplay d = display;
            if (d == null || d.getDisplay() == null) return false;
            if (displayId != d.getDisplay().getDisplayId()) return false;
            if (x < 0 || y < 0 || x >= displayWidth || y >= displayHeight) return false;
            String r = exec("input", "-d", String.valueOf(displayId), "tap", String.valueOf(x), String.valueOf(y));
            boolean ok = !failed(r);
            Log.i(TAG, "hidden tap " + x + "," + y + " on display " + displayId + ": " + (ok ? "ok" : r));
            return ok;
        } catch (Throwable t) {
            Log.w(TAG, "tap", t);
            return false;
        }
    }

    @Override
    public synchronized boolean zoom(int displayId, boolean zoomIn) {
        // Only our own hidden display, and only the fixed pinch spot inside its bounds.
        try {
            VirtualDisplay d = display;
            if (d == null || d.getDisplay() == null) return false;
            if (displayId != d.getDisplay().getDisplayId()) return false;
            if (ProjectionGeometry.ZOOM_X < 0 || ProjectionGeometry.ZOOM_X >= displayWidth) return false;
            if (ProjectionGeometry.ZOOM_Y - ProjectionGeometry.ZOOM_FAR < 0
                    || ProjectionGeometry.ZOOM_Y + ProjectionGeometry.ZOOM_FAR >= displayHeight) return false;
            boolean ok = injectPinch(displayId, zoomIn);
            Log.i(TAG, "hidden pinch " + (zoomIn ? "zoom-in" : "zoom-out") + " on display " + displayId + ": " + (ok ? "ok" : "failed"));
            return ok;
        } catch (Throwable t) {
            Log.w(TAG, "zoom", t);
            return false;
        }
    }

    /**
     * Injects a real two-finger pinch as a MotionEvent with two pointers on the hidden display.
     * Shell (our UID) holds INJECT_EVENTS, so the hidden InputManager accepts it; the event must
     * carry the hidden display's id or it would land on the phone panel instead.
     */
    private static boolean injectPinch(int displayId, boolean zoomIn) throws Exception {
        Class<?> imc = Class.forName("android.hardware.input.InputManager");
        Object im = imc.getMethod("getInstance").invoke(null);
        if (im == null) {
            Log.w(TAG, "pinch: no InputManager instance");
            return false;
        }
        Method inject = imc.getMethod("injectInputEvent", InputEvent.class, int.class);
        Method setDisplayId = MotionEvent.class.getMethod("setDisplayId", int.class);

        int startHalf = zoomIn ? ProjectionGeometry.ZOOM_NEAR : ProjectionGeometry.ZOOM_FAR;
        int endHalf = zoomIn ? ProjectionGeometry.ZOOM_FAR : ProjectionGeometry.ZOOM_NEAR;

        MotionEvent.PointerProperties[] pp = {
                new MotionEvent.PointerProperties(), new MotionEvent.PointerProperties()
        };
        pp[0].id = 0;
        pp[0].toolType = MotionEvent.TOOL_TYPE_FINGER;
        pp[1].id = 1;
        pp[1].toolType = MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords[] pc = {
                new MotionEvent.PointerCoords(), new MotionEvent.PointerCoords()
        };
        pc[0].x = ProjectionGeometry.ZOOM_X;
        pc[1].x = ProjectionGeometry.ZOOM_X;
        pc[0].size = 1f;
        pc[1].size = 1f;

        long down = SystemClock.uptimeMillis();
        boolean ok = true;

        // Finger 0 lands first, finger 1 joins, both travel, finger 1 lifts, finger 0 lifts.
        pc[0].y = ProjectionGeometry.ZOOM_Y - startHalf;
        pc[1].y = ProjectionGeometry.ZOOM_Y + startHalf;
        pc[0].pressure = 1f;
        pc[1].pressure = 1f;
        ok &= injectTouch(im, inject, setDisplayId, displayId, down, down, MotionEvent.ACTION_DOWN, 1, pp, pc);

        long when = down + ZOOM_STEP_MS;
        SystemClock.sleep(ZOOM_STEP_MS);
        ok &= injectTouch(im, inject, setDisplayId, displayId, down, when,
                MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, pp, pc);

        for (int i = 1; i <= ZOOM_STEPS && ok; i++) {
            int half = startHalf + (endHalf - startHalf) * i / ZOOM_STEPS;
            pc[0].y = ProjectionGeometry.ZOOM_Y - half;
            pc[1].y = ProjectionGeometry.ZOOM_Y + half;
            when = down + ZOOM_STEP_MS * (i + 1);
            long wait = when - SystemClock.uptimeMillis();
            if (wait > 0) SystemClock.sleep(wait);
            ok &= injectTouch(im, inject, setDisplayId, displayId, down, when, MotionEvent.ACTION_MOVE, 2, pp, pc);
        }

        when = down + ZOOM_STEP_MS * (ZOOM_STEPS + 2);
        long wait = when - SystemClock.uptimeMillis();
        if (wait > 0) SystemClock.sleep(wait);
        pc[1].pressure = 0f;
        ok &= injectTouch(im, inject, setDisplayId, displayId, down, when,
                MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, pp, pc);

        when = down + ZOOM_STEP_MS * (ZOOM_STEPS + 3);
        wait = when - SystemClock.uptimeMillis();
        if (wait > 0) SystemClock.sleep(wait);
        pc[0].pressure = 0f;
        ok &= injectTouch(im, inject, setDisplayId, displayId, down, when, MotionEvent.ACTION_UP, 1, pp, pc);
        return ok;
    }

    private static boolean injectTouch(Object im, Method inject, Method setDisplayId, int displayId,
                                       long down, long when, int action, int pointers,
                                       MotionEvent.PointerProperties[] pp, MotionEvent.PointerCoords[] pc) {
        MotionEvent ev = MotionEvent.obtain(down, when, action, pointers, pp, pc, 0, 0,
                1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            setDisplayId.invoke(ev, displayId);
            Object r = inject.invoke(im, ev, 0); // 0 = INJECT_INPUT_EVENT_MODE_ASYNC
            boolean ok = !(r instanceof Boolean) || (Boolean) r;
            if (!ok) Log.w(TAG, "pinch: injectInputEvent refused at action 0x" + Integer.toHexString(action));
            return ok;
        } catch (Throwable t) {
            Log.w(TAG, "pinch: inject failed at action 0x" + Integer.toHexString(action) + ": " + t);
            return false;
        } finally {
            ev.recycle();
        }
    }

    /**
     * The phone's system night mode. `settings secure ui_night_mode` is the rider's own setting
     * (0 auto, 1 no, 2 yes, 3 custom schedule, 4 custom bedtime). The app reads the original before
     * changing anything and passes it back to setNightMode(); the original is also journalled here
     * so restoreNightMode(), cleanup(), client death or a restarted helper put it back.
     */
    @Override
    public synchronized int currentNightMode() {
        return readNightMode();
    }

    @Override
    public synchronized boolean setNightMode(boolean night, int original) {
        try {
            if (original >= 0 && original <= 4) {
                if (nightModeBefore == NIGHT_UNSET) {
                    nightModeBefore = original;
                    writeJournal(NIGHT_JOURNAL, String.valueOf(original));
                }
            } else if (nightModeBefore == NIGHT_UNSET) {
                Log.w(TAG, "night mode: no original value supplied; it will not be restored automatically");
            }
            return applyNightMode(night ? "yes" : "no");
        } catch (Throwable t) {
            Log.w(TAG, "setNightMode", t);
            return false;
        }
    }

    @Override
    public synchronized boolean restoreNightMode(int original) {
        int v = (original >= 0 && original <= 4) ? original : nightModeBefore;
        if (v < 0 || v > 4) {
            Log.w(TAG, "night mode: nothing to restore (original=" + original + ")");
            return false;
        }
        String arg = nightModeArg(v);
        if (arg == null) return false;
        boolean ok = applyNightMode(arg);
        if (ok) {
            nightModeBefore = NIGHT_UNSET;
            deleteJournal(NIGHT_JOURNAL);
        } else {
            Log.w(TAG, "night mode: restore to " + arg + " failed; keeping the journal for a retry");
        }
        return ok;
    }

    private static int readNightMode() {
        String cur = exec("settings", "get", "secure", "ui_night_mode").trim();
        try {
            return Integer.parseInt(cur);
        } catch (NumberFormatException e) {
            Log.w(TAG, "night mode: cannot read ui_night_mode ('" + cur + "')");
            return -1;
        }
    }

    private static boolean applyNightMode(String arg) {
        String r = exec("cmd", "uimode", "night", arg);
        boolean ok = r.toLowerCase(Locale.ROOT).contains("night mode: " + arg);
        Log.i(TAG, "phone night mode -> " + arg + " (" + r + ")");
        return ok;
    }

    private static String nightModeArg(int value) {
        switch (value) {
            case 0: return "auto";
            case 1: return "no";
            case 2: return "yes";
            case 3: return "custom_schedule";
            case 4: return "custom_bedtime";
            default:
                Log.w(TAG, "night mode before was " + value + "; not restoring");
                return null;
        }
    }

    private static boolean failed(String out) {
        if (out == null) return true;
        String s = out.toLowerCase(Locale.ROOT);
        return s.contains("exception") || s.contains("error");
    }

    @Override
    public void release() {
        // Do not hold the helper monitor while waiting: a Layers check may be waiting to enter
        // one of the synchronized methods (launchMaps) before it can notice the abort.
        abortLayers();
        awaitLayersStopped(2000);
        cleanup();
    }

    /** Tells an in-flight Layers check (in this helper or the app accessibility service) to stop. */
    private void abortLayers() {
        layersAbort = true;
        IMapsLayersAutomation a = layersAutomation();
        if (a != null) {
            try {
                a.cancelLayers();
            } catch (Throwable t) {
                Log.w(TAG, "maps layers: cancel shortcut: " + t);
            }
        }
    }

    private void awaitLayersStopped(long timeoutMs) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        while (layersBusy.get() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50);
    }

    private synchronized void cleanup() {
        // Only wake the panel if Ride Lock turned it off; never light a phone the rider had put to sleep.
        panel.restore();
        if (nightModeBefore != NIGHT_UNSET) restoreNightMode(nightModeBefore);
        try {
            // Hand Google Maps back to the phone screen before the hidden display disappears.
            String[] m = mapsTask().trim().split(" ");
            if (display != null && m.length == 2 && Integer.parseInt(m[1]) == display.getDisplay().getDisplayId()) {
                String r = moveTaskRaw(Integer.parseInt(m[0]), 0);
                Log.i(TAG, "returned Maps to the phone: " + r);
            }
        } catch (Exception ignored) {
        }
        restorePip();
        if (display != null) {
            int id = -1;
            try {
                if (display.getDisplay() != null) id = display.getDisplay().getDisplayId();
            } catch (Exception ignored) {
            }
            // Let any in-flight offloaded composition frame finish before the virtual display goes
            // away: SurfaceFlinger presents GPU-composited virtual displays on a background thread.
            writeJournal(DISPLAY_JOURNAL, "releasing id=" + id + " at " + System.currentTimeMillis());
            SystemClock.sleep(DISPLAY_SETTLE_MS);
            try {
                display.release();
            } catch (Exception ignored) {
            }
            display = null;
            writeJournal(DISPLAY_JOURNAL, "released id=" + id + " at " + System.currentTimeMillis());
            Log.i(TAG, "hidden display released: id=" + id);
        }
    }

    // ------------------------------------------------------------------ crash-safe journal

    /** Undo system changes a previous helper instance made but could not restore (it was killed). */
    private synchronized void recoverJournal() {
        String pip = readJournal(PIP_JOURNAL);
        if (pip != null) {
            if (SAFE_VALUE.matcher(pip).matches() && !"ignore".equals(pip)) {
                exec("appops", "set", MAPS, "PICTURE_IN_PICTURE", pip);
            }
            deleteJournal(PIP_JOURNAL);
            Log.i(TAG, "recovered leftover PiP app-op -> " + pip);
        }
        String night = readJournal(NIGHT_JOURNAL);
        if (night != null) {
            boolean ok = false;
            try {
                String arg = nightModeArg(Integer.parseInt(night));
                if (arg != null) {
                    ok = applyNightMode(arg);
                    Log.i(TAG, "recovered leftover night mode -> " + arg + (ok ? "" : " (failed, will retry)"));
                }
            } catch (Exception ignored) {
            }
            if (ok) deleteJournal(NIGHT_JOURNAL);
        }
    }

    private static void writeJournal(String path, String value) {
        try (FileOutputStream out = new FileOutputStream(path)) {
            out.write(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.w(TAG, "journal write " + path + ": " + e.getMessage());
        }
    }

    private static String readJournal(String path) {
        String s = readSmallFile(path, 32);
        return s == null ? null : s.trim();
    }

    private static String readSmallFile(String path, int max) {
        try {
            File f = new File(path);
            if (!f.exists() || f.length() <= 0) return null;
            int len = (int) Math.min(f.length(), max);
            byte[] b = new byte[len];
            int off = 0;
            try (FileInputStream in = new FileInputStream(f)) {
                while (off < b.length) {
                    int n = in.read(b, off, b.length - off);
                    if (n < 0) break;
                    off += n;
                }
            }
            return new String(b, 0, off, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private static void deleteJournal(String path) {
        try {
            new File(path).delete();
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------ privileged plumbing

    // Deliberate hidden-API use: the Shizuku helper runs as shell/root in a plain Java process, and
    // the only way to reach the system Context (for DisplayManager / SurfaceControl / InputManager)
    // there is ActivityThread's internals. AOSP-pinned for the Pixel/Nothing ROMs this app targets.
    @SuppressLint({"PrivateApi", "DiscouragedPrivateApi"})
    static Context shellContext() throws Exception {
        Class<?> at = Class.forName("android.app.ActivityThread");
        Object thread = at.getMethod("currentActivityThread").invoke(null);
        if (thread == null) {
            Constructor<?> ctor = at.getDeclaredConstructor();
            ctor.setAccessible(true);
            thread = ctor.newInstance();
            Field cur = at.getDeclaredField("sCurrentActivityThread");
            cur.setAccessible(true);
            cur.set(null, thread);
        }
        Context sys = (Context) at.getDeclaredMethod("getSystemContext").invoke(thread);
        return new ContextWrapper(sys) {
            @Override
            public String getPackageName() {
                return "com.android.shell";
            }

            @Override
            public String getOpPackageName() {
                return "com.android.shell";
            }
        };
    }

    static DisplayManager newDisplayManager(Context ctx) throws Exception {
        Constructor<DisplayManager> c = DisplayManager.class.getDeclaredConstructor(Context.class);
        c.setAccessible(true);
        return c.newInstance(ctx);
    }

    /**
     * Run one system command as an argument array (no shell, so no quoting/injection surprises),
     * with merged stderr and a hard timeout. Returns trimmed UTF-8 output, or a string starting
     * with "error:" when the command failed or timed out.
     */
    static String exec(String... argv) {
        return exec(EXEC_TIMEOUT_MS, argv);
    }

    static String exec(long timeoutMs, String... argv) {
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(argv);
            pb.redirectErrorStream(true);
            p = pb.start();
            final Process proc = p;
            final ByteArrayOutputStream bo = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> {
                byte[] b = new byte[4096];
                try (InputStream in = proc.getInputStream()) {
                    int n;
                    while ((n = in.read(b)) > 0) {
                        if (bo.size() < 256 * 1024) bo.write(b, 0, n);
                    }
                } catch (Exception ignored) {
                }
            }, "helper-exec-reader");
            reader.setDaemon(true);
            reader.start();
            boolean done = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            if (!done) {
                p.destroyForcibly();
                p.waitFor(1, TimeUnit.SECONDS);
                reader.join(200);
                Log.w(TAG, "command timed out: " + argv[0]);
                return "error: timed out: " + argv[0];
            }
            reader.join(500);
            return bo.toString(StandardCharsets.UTF_8.name()).trim();
        } catch (Exception e) {
            return "error: " + e;
        } finally {
            if (p != null) p.destroy();
        }
    }

    /**
     * Physical panel sleep/wake through the same power-key path the rider uses.
     *
     * Earlier builds called SurfaceControl.setDisplayPowerMode with a token fetched from
     * DisplayControl, which meant loading libandroid_servers.so into the helper. On Android 17
     * (Nothing OS) that library's JNI_OnLoad registers a ROM-specific server class that is not on
     * the helper's boot classpath and aborts the process, so the helper never started. The shell
     * `input` command delivers KEYCODE_SLEEP / KEYCODE_WAKEUP to PowerManager exactly like the
     * power button, with no hidden native libraries involved.
     */
    static final class Panel {
        private static final String KEY_SLEEP = "223"; // KEYCODE_SLEEP
        private static final String KEY_WAKE = "224";  // KEYCODE_WAKEUP
        boolean forcedOff;

        synchronized boolean set(boolean on) {
            String key = on ? KEY_WAKE : KEY_SLEEP;
            String r = exec("input", "keyevent", key);
            if (failed(r)) {
                Log.w(TAG, "panel " + (on ? "on" : "off") + " failed: " + r);
                return false;
            }
            forcedOff = !on;
            Log.i(TAG, on ? "panel on (wakeup key)" : "panel off (sleep key)");
            return true;
        }

        synchronized void restore() {
            // Only wake the panel if Ride Lock turned it off; never light a phone the rider put to sleep.
            if (!forcedOff) return;
            forcedOff = false;
            // The rider may already have woken the phone (and then ended the ride): don't send a redundant key.
            if (exec("dumpsys", "power").contains("mWakefulness=Awake")) return;
            String r = exec("input", "keyevent", KEY_WAKE);
            Log.i(TAG, "panel restored: " + (failed(r) ? r : "ok"));
        }
    }
}
