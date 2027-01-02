package com.tailgunner450.app;

import android.os.IBinder;
import android.view.Surface;

// Runs inside the shell/root process started by Shizuku. Deliberately narrow:
// no arbitrary shell command method, no vehicle/ECU/firmware functions.
interface IDashPrivileged {
    // Shizuku calls this when the user service is unbound; must exit the process.
    void destroy() = 16777114;

    // If this binder dies (app crashed/killed), the helper restores the phone and exits.
    void setClient(IBinder client) = 1;

    // Create the hidden trusted display rendering into the supplied surface. Returns display id or -1.
    int createDisplay(in Surface surface, int width, int height, int dpi, float refreshHz) = 2;

    // Bring Google Maps to the front on the hidden display this helper created. The phone panel
    // (display 0) is refused: nothing in the app may open Maps on the rider's screen. The command
    // is fixed in the helper; no caller-supplied shell arguments.
    boolean launchMaps(int displayId) = 3;

    // "taskId displayId" for Google Maps, or empty when Maps is not running.
    String mapsTask() = 4;

    // Move a running task to another display. Returns the tool output.
    String moveTask(int taskId, int displayId) = 5;

    // Phone panel power on/off while keeping the device awake. False when the ROM refuses.
    boolean setPanel(boolean on) = 6;

    // Inject one of a small allow-list of key events (answer, end call, wake, sleep).
    boolean key(int code) = 7;

    // Tap once on the hidden display this helper created (bounds-checked). Used only to press
    // Google Maps' compass button when its 2D north-up view has replaced the 3D heading-up live view.
    boolean tap(int displayId, int x, int y) = 9;

    // Two-finger pinch on the hidden display this helper created (display id checked; fixed spot
    // inside the projected map crop). zoomIn spreads the fingers (Google Maps zooms in), false
    // brings them together (zooms out).
    boolean zoom(int displayId, boolean zoomIn) = 10;

    // The phone's current system night mode (Settings.Secure "ui_night_mode"), or -1 if unreadable.
    // 0 auto, 1 no, 2 yes, 3 custom schedule, 4 custom bedtime.
    int currentNightMode() = 13;

    // Set the phone's system night mode, which Google Maps' "Automatic" colour scheme follows.
    // `original` is the rider's own value (from currentNightMode() before the first change); it is
    // journalled so restoreNightMode(), release() or a crashed helper can put it back.
    boolean setNightMode(boolean night, int original) = 11;

    // Put the phone's system night mode back to the rider's original value and clear the journal.
    // False when the value is unknown or the ROM refused the change (journal is kept for a retry).
    boolean restoreNightMode(int original) = 12;

    // Release the hidden display, hand Maps back to the phone and restore app-ops and night mode.
    void release() = 8;

    // Make sure Google Maps' "Traffic" and "Raised buildings" map layers are switched on for the
    // projected navigation. Maps only offers those toggles on its normal browse screen and forgets
    // "Raised buildings" when its process restarts. When Maps is already the focused window on the
    // phone (the rider opened it) and is not navigating, this checks the Layers menu, switches on
    // what is off, confirms it and closes the menu. It never opens or launches Google Maps:
    // without Maps already in front it returns "not in front" without touching anything.
    // Returns a short status string; never throws and never touches anything else in Maps.
    String ensureMapsLayers() = 14;

    // True when Google Maps is the focused window on the phone's own display (display 0). Used to
    // arm automatic projection only after the rider has opened Maps on the phone, and to run the
    // Layers check only while Maps is already in front.
    boolean mapsOnPhoneForeground() = 17;

    // Supply the app-process accessibility shortcut that performs the same Layers check in a
    // couple of seconds (Maps only), or null when it is switched off. The helper still owns the
    // Maps launch, the once-per-process journal and the uiautomator fallback.
    void setLayersAutomation(IBinder automation) = 15;

    // Bring a user-chosen, launchable app to the phone's front for the dash stick-down quick
    // launch while our UI is backgrounded. `component` is a validated flattened pkg/activity
    // component and is only used with a fixed `am start -n` command; no other arguments or shell
    // syntax can pass through. Explicit components also avoid the work-profile chooser.
    boolean launchActivity(String component) = 16;
}
