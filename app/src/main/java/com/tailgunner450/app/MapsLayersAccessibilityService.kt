package com.tailgunner450.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Google Maps-only accessibility shortcut for the browse-screen Layers toggles (Traffic and
 * Raised buildings). It is deliberately tiny and scoped by res/xml/maps_layers_accessibility.xml
 * to com.google.android.apps.maps: the platform only delivers Google Maps events/windows to it,
 * and the code defensively checks the active root's package too.
 *
 * The Shizuku helper keeps the once-per-Maps-process journal and checks that Google Maps is
 * already focused on the phone before it runs a check; it never opens Maps itself. When this
 * service is switched on, the helper asks its binder ([IMapsLayersAutomation]) to do the UI part
 * in-process: read the node tree, open Layers with one tap at the control's centre, click the
 * Traffic and Raised buildings check-boxes directly (with a single-tap retry when a control does
 * not respond to the accessibility click), confirm both are on and close the menu. No uiautomator
 * process, no input-tap processes and no fixed multi-second sleeps. When it is off, the helper's
 * uiautomator routine runs unchanged.
 */
class MapsLayersAccessibilityService : AccessibilityService() {

    private enum class Phase { WAIT_MAPS, OPENING_MENU, MENU, CLOSING, ABORTING }

    private inner class Job(
        val deadline: Long,
        val startedAt: Long,
        val done: (String) -> Unit
    ) {
        var phase = Phase.WAIT_MAPS
        var finished = false
        var cancelRequested = false
        var phaseAt = startedAt
        var firstContentAt = 0L
        var missingSince = 0L
        var missingLogged = false
        var layersTaps = 0
        var lastLayersTapAt = 0L
        var menuTouched = false
        var initialCaptured = false
        var trafficWasOn = false
        var buildingsWasOn = false
        var trafficTaps = 0
        var trafficTapAt = 0L
        var buildingsTaps = 0
        var buildingsTapAt = 0L
        var closeAt = 0L
        var closeBackSent = false
        var abortAt = 0L
        var abortResult = ""
        var abortActed = false
        var abortActionAt = 0L
        var abortBackSent = false

        fun finish(result: String) {
            if (finished) return
            finished = true
            if (job === this) job = null
            val ms = SystemClock.uptimeMillis() - startedAt
            Log.i(TAG, "finish '$result' in $ms ms")
            done(result)
        }
    }

    private class ScanResult(
        val snapshot: LayersSnapshot,
        val layersNode: AccessibilityNodeInfo?,
        val trafficNode: AccessibilityNodeInfo?,
        val buildingsNode: AccessibilityNodeInfo?,
        val closeNode: AccessibilityNodeInfo?,
        /** False when the tree came from a visible Maps window that is not the window in front. */
        val activeWindow: Boolean = true
    )

    private class RootPick(val root: AccessibilityNodeInfo?, val active: Boolean)

    private val main = Handler(Looper.getMainLooper())
    private val tick = Runnable { step() }
    private var job: Job? = null
    private var cancelGraceUntil = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
        Log.i(TAG, "connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Content changed while a Layers check is running: look right away instead of waiting
        // for the next poll tick. Events for other packages never arrive (package-scoped config).
        if (job != null) scheduleStep(0L)
    }

    override fun onInterrupt() {
        requestCancel()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        // Android is taking the connection away (disabled in Settings, uiautomator taking over,
        // service rebind): stop any in-flight check and close a menu we opened.
        cancelGraceUntil = SystemClock.uptimeMillis() + CANCEL_GRACE_MS
        requestCancelOnMain()
        clearActive()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        clearActive()
        main.removeCallbacksAndMessages(null)
        job?.finish(LayersResult.CANCELLED)
        job = null
        super.onDestroy()
    }

    private fun clearActive() {
        if (active === this) {
            active = null
            Log.i(TAG, "disconnected")
        }
    }

    // ------------------------------------------------------------------ binder side

    /**
     * Called on a binder thread from the helper. Posts the work to the main thread and waits for
     * the job's result, so the helper's call stays synchronous while no Android UI work happens
     * off the main thread. Always returns within the helper's limit plus a small safety margin.
     */
    internal fun runLayersRequest(timeoutMs: Long): String {
        val waitMs = timeoutMs.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)
        val latch = CountDownLatch(1)
        val result = AtomicReference(STUCK_RESULT)
        val now = SystemClock.uptimeMillis()
        val newJob = Job(now + waitMs, now) { r ->
            result.set(r)
            latch.countDown()
        }
        val posted = main.post {
            if (SystemClock.uptimeMillis() < cancelGraceUntil) {
                newJob.finish(LayersResult.CANCELLED)
                return@post
            }
            if (job != null) {
                newJob.finish(LayersResult.BUSY)
                return@post
            }
            job = newJob
            Log.i(TAG, "start (limit ${waitMs} ms)")
            step()
        }
        if (!posted) return LayersResult.UNAVAILABLE
        val completed = try {
            latch.await(waitMs + COMPLETION_GRACE_MS, TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) {
            // Android can interrupt a binder thread that is waiting on a nested call when the
            // caller's thread is interrupted (the ride is tearing down). Stop the job the same
            // way a cancel does and tell the helper it was cancelled rather than timed out.
            Thread.currentThread().interrupt()
            main.post {
                cancelGraceUntil = SystemClock.uptimeMillis() + CANCEL_GRACE_MS
                requestCancelOnMain()
            }
            return LayersResult.CANCELLED
        }
        if (completed) return result.get()
        // Safety net: never let the helper fall back while this job could still be touching Maps.
        // The result string is deliberately not the clean timeout the helper may fall back on.
        main.post {
            if (job === newJob && !newJob.finished) {
                cancelGraceUntil = SystemClock.uptimeMillis() + CANCEL_GRACE_MS
                requestCancelOnMain()
            } else if (!newJob.finished) {
                newJob.finish(LayersResult.CANCELLED)
            }
        }
        return STUCK_RESULT
    }

    /** Called on a binder thread by the helper when the ride ends or the helper is released. */
    internal fun requestCancel() {
        main.post {
            cancelGraceUntil = SystemClock.uptimeMillis() + CANCEL_GRACE_MS
            requestCancelOnMain()
        }
    }

    private fun requestCancelOnMain() {
        val j = job ?: return
        if (j.finished) return
        j.cancelRequested = true
        if (j.phase != Phase.ABORTING) beginAbort(j, LayersResult.CANCELLED)
        else j.abortResult = LayersResult.CANCELLED
        step()
    }

    // ------------------------------------------------------------------ state machine (main thread)

    private fun scheduleStep(delayMs: Long) {
        main.removeCallbacks(tick)
        main.postDelayed(tick, delayMs)
    }

    private fun step() {
        val j = job ?: return
        if (j.finished) return
        main.removeCallbacks(tick)
        try {
            if (j.phase != Phase.ABORTING) {
                when {
                    j.cancelRequested -> beginAbort(j, LayersResult.CANCELLED)
                    SystemClock.uptimeMillis() >= j.deadline -> beginAbort(j, TIMEOUT_RESULT)
                }
            }
            if (!j.finished) {
                when (j.phase) {
                    Phase.WAIT_MAPS -> stepWaitMaps(j)
                    Phase.OPENING_MENU -> stepOpeningMenu(j)
                    Phase.MENU -> stepMenu(j)
                    Phase.CLOSING -> stepClosing(j)
                    Phase.ABORTING -> stepAborting(j)
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "error: $t")
            if (!j.finished) {
                if (j.phase == Phase.ABORTING) finish(j, j.abortResult)
                else beginAbort(j, "error: " + (t.message ?: t.javaClass.simpleName))
            }
        } finally {
            if (!j.finished) scheduleStep(POLL_MS)
        }
    }

    private fun finish(j: Job, result: String) {
        j.finish(result)
    }

    private fun beginAbort(j: Job, result: String) {
        if (j.finished) return
        if (j.phase == Phase.ABORTING) {
            j.abortResult = result
            return
        }
        if (!j.menuTouched) {
            finish(j, result)
            return
        }
        j.phase = Phase.ABORTING
        j.abortResult = result
        j.abortAt = SystemClock.uptimeMillis()
        j.abortActed = false
        j.abortBackSent = false
        j.abortActionAt = j.abortAt
        Log.i(TAG, "stopping: $result")
    }

    private fun stepWaitMaps(j: Job) {
        val scan = scan()
        val s = scan.snapshot
        val now = SystemClock.uptimeMillis()
        if (!s.mapsVisible) {
            j.firstContentAt = 0L
            // Diagnostic only: a long stretch with no Google Maps tree is what a timeout looks
            // like in the log (normally the tree appears within the first few scans).
            if (j.missingSince == 0L) {
                j.missingSince = now
            } else if (now - j.missingSince >= NO_MAPS_TIMEOUT_MS) {
                // Nothing has been touched yet, so finish cleanly with the timeout result; the
                // helper then runs its proven uiautomator routine instead of waiting out 9 s.
                beginAbort(j, TIMEOUT_RESULT)
                return
            } else if (!j.missingLogged && now - j.missingSince >= NO_MAPS_LOG_MS) {
                j.missingLogged = true
                Log.i(TAG, "no Google Maps window seen yet (${now - j.missingSince} ms)")
            }
            return
        }
        j.missingSince = 0L
        if (s.menuOpen) {
            if (s.togglesPresent) {
                enterMenu(j, s)
                // Act on the scan that found the menu instead of scanning the same window again.
                stepMenu(j, scan)
            } else {
                // A Layers menu is already up but its toggles are not readable yet. Remember we
                // touched it so a cancel/failure closes it, and give it the same open timeout.
                j.menuTouched = true
                j.phase = Phase.OPENING_MENU
                j.phaseAt = now
                j.lastLayersTapAt = 0L
            }
            return
        }
        if (s.layersButton) {
            j.firstContentAt = 0L
            tapLayers(j, scan.layersNode)
            return
        }
        if (!s.hasContent) return
        if (j.firstContentAt == 0L) {
            j.firstContentAt = now
        } else if (now - j.firstContentAt >= NO_LAYERS_SETTLE_MS) {
            Log.i(TAG, "Maps is not on its browse screen (navigating?); left unchanged")
            finish(j, LayersResult.NOT_BROWSING)
        }
    }

    private fun tapLayers(j: Job, node: AccessibilityNodeInfo?) {
        if (node == null || j.layersTaps >= 2) return
        j.layersTaps++
        j.menuTouched = true
        val now = SystemClock.uptimeMillis()
        j.lastLayersTapAt = now
        if (j.layersTaps == 1) j.phaseAt = now
        j.phase = Phase.OPENING_MENU
        Log.i(TAG, "tap Layers (attempt ${j.layersTaps})")
        // Maps' Layers button is a map overlay whose accessibility ACTION_CLICK is accepted but
        // does nothing (measured on Maps 26.50), so open it with a real single-finger tap at the
        // node's centre straight away. Measured open time is ~190 ms, well inside the retry wait.
        if (!clickNode(node, preferGesture = true)) {
            Log.w(TAG, "Layers tap was not accepted by the system")
        }
    }

    private fun stepOpeningMenu(j: Job) {
        val scan = scan()
        val s = scan.snapshot
        val now = SystemClock.uptimeMillis()
        if (s.menuOpen && s.togglesPresent) {
            enterMenu(j, s)
            // Act on the scan that found the menu instead of scanning the same window again.
            stepMenu(j, scan)
            return
        }
        if (s.menuOpen) j.menuTouched = true
        if (now - j.phaseAt >= OPEN_MENU_TIMEOUT_MS) {
            beginAbort(j, "error: Layers toggles not found")
            return
        }
        if (!s.menuOpen && j.layersTaps in 1 until 2 && now - j.lastLayersTapAt >= OPEN_MENU_RETRY_MS) {
            val node = scan.layersNode
            if (node != null) tapLayers(j, node)
        }
    }

    private fun enterMenu(j: Job, s: LayersSnapshot) {
        if (!j.initialCaptured) {
            j.initialCaptured = true
            j.trafficWasOn = s.traffic == true
            j.buildingsWasOn = s.buildings == true
            Log.i(TAG, "menu open (Traffic=${s.traffic}, Raised buildings=${s.buildings})")
        }
        j.menuTouched = true
        j.phase = Phase.MENU
    }

    private fun stepMenu(j: Job, current: ScanResult? = null) {
        val scan = current ?: scan()
        val s = scan.snapshot
        val now = SystemClock.uptimeMillis()
        if (!s.menuOpen) {
            beginAbort(j, "error: Layers menu closed unexpectedly")
            return
        }
        if (!s.togglesPresent) {
            beginAbort(j, "error: Layers toggles not found")
            return
        }
        when {
            s.traffic == false -> {
                if (j.trafficTaps == 0) {
                    j.trafficTaps = 1
                    j.trafficTapAt = now
                    Log.i(TAG, "tap Traffic")
                    if (!clickNode(scan.trafficNode, preferGesture = false)) {
                        Log.w(TAG, "Traffic tap was not accepted by the system")
                    }
                } else if (now - j.trafficTapAt >= TOGGLE_SETTLE_MS) {
                    if (j.trafficTaps >= 2) {
                        beginAbort(j, "error: could not confirm both layers")
                        return
                    }
                    j.trafficTaps = 2
                    j.trafficTapAt = now
                    Log.i(TAG, "tap Traffic again with a gesture")
                    if (!clickNode(scan.trafficNode, preferGesture = true)) {
                        Log.w(TAG, "Traffic gesture was not accepted by the system")
                    }
                }
            }
            s.buildings == false -> {
                if (j.buildingsTaps == 0) {
                    j.buildingsTaps = 1
                    j.buildingsTapAt = now
                    Log.i(TAG, "tap Raised buildings")
                    if (!clickNode(scan.buildingsNode, preferGesture = false)) {
                        Log.w(TAG, "Raised buildings tap was not accepted by the system")
                    }
                } else if (now - j.buildingsTapAt >= TOGGLE_SETTLE_MS) {
                    if (j.buildingsTaps >= 2) {
                        beginAbort(j, "error: could not confirm both layers")
                        return
                    }
                    j.buildingsTaps = 2
                    j.buildingsTapAt = now
                    Log.i(TAG, "tap Raised buildings again with a gesture")
                    if (!clickNode(scan.buildingsNode, preferGesture = true)) {
                        Log.w(TAG, "Raised buildings gesture was not accepted by the system")
                    }
                }
            }
            else -> {
                // Both check-boxes read as checked; close the sheet.
                j.phase = Phase.CLOSING
                j.closeAt = now
                j.closeBackSent = false
                Log.i(TAG, "tap Close menu")
                if (!clickNode(scan.closeNode, preferGesture = false)) {
                    j.closeBackSent = true
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
            }
        }
    }

    private fun stepClosing(j: Job) {
        val now = SystemClock.uptimeMillis()
        // Closing only needs the sheet's Close node/closed state, which works on a visible Maps
        // window even when another window has since come to the front.
        val scan = scan(allowBackgroundMaps = true)
        if (!scan.snapshot.menuOpen) {
            val msg = LayersPlan.successMessage(j.trafficWasOn, j.buildingsWasOn)
            finish(j, LayersResult.ok(msg))
            return
        }
        val since = now - j.closeAt
        if (!j.closeBackSent && since >= CLOSE_MENU_WAIT_MS) {
            j.closeBackSent = true
            j.closeAt = now
            if (scan.activeWindow) {
                Log.i(TAG, "menu still open; pressing Back")
                performGlobalAction(GLOBAL_ACTION_BACK)
            } else {
                Log.w(TAG, "menu still open behind another window; not pressing Back")
            }
            return
        }
        if (j.closeBackSent && since >= CLOSE_BACK_WAIT_MS) {
            beginAbort(j, "error: could not close Layers menu")
        }
    }

    private fun stepAborting(j: Job) {
        val now = SystemClock.uptimeMillis()
        if (now - j.abortAt >= ABORT_MAX_MS) {
            finish(j, j.abortResult)
            return
        }
        // An abort must put Maps back even if the rider has switched to another app or pulled
        // down the notification shade in the meantime: the sheet usually still exists as a
        // visible Maps window and its Close node can be clicked without touching the front app.
        // Global Back and touch gestures are only ever used while Maps is the window in front.
        val scan = scan(allowBackgroundMaps = true)
        if (scan.snapshot.menuOpen) {
            if (!j.abortActed) {
                j.abortActed = true
                j.abortActionAt = now
                val clicked = if (scan.activeWindow) {
                    clickNode(scan.closeNode, preferGesture = false)
                } else {
                    accessibilityClick(scan.closeNode)
                }
                if (clicked) return
                if (!scan.activeWindow) {
                    finish(j, j.abortResult)
                    return
                }
                j.abortBackSent = true
                performGlobalAction(GLOBAL_ACTION_BACK)
                return
            }
            val since = now - j.abortActionAt
            if (!j.abortBackSent && since >= ABORT_RETRY_MS) {
                if (!scan.activeWindow) {
                    finish(j, j.abortResult)
                    return
                }
                j.abortBackSent = true
                j.abortActionAt = now
                performGlobalAction(GLOBAL_ACTION_BACK)
                return
            }
            if (j.abortBackSent && since >= ABORT_BACK_WAIT_MS) {
                finish(j, j.abortResult)
            }
            return
        }
        // If we only just tapped Layers, give the sheet a moment to appear so we can close it
        // instead of leaving it open behind us.
        if (!j.abortActed && j.lastLayersTapAt > 0L && now - j.lastLayersTapAt < ABORT_GRACE_MS) return
        finish(j, j.abortResult)
    }

    // ------------------------------------------------------------------ node tree

    /**
     * Reads only Google Maps' node tree (see [pickRoot]). The tree is walked node by node
     * because Maps' Layers button and menu rows are virtual/custom views that the framework's
     * text lookup (findAccessibilityNodeInfosByText) does not return (measured on Maps 26.50: it
     * found none of them, while the walk does).
     */
    private fun scan(allowBackgroundMaps: Boolean = false): ScanResult {
        val t0 = SystemClock.uptimeMillis()
        val pick = pickRoot(allowBackgroundMaps)
        val root = pick.root ?: return ScanResult(LayersSnapshot(), null, null, null, null)
        val t1 = SystemClock.uptimeMillis()
        var hasContent = false
        var layersNode: AccessibilityNodeInfo? = null
        var trafficNode: AccessibilityNodeInfo? = null
        var trafficChecked: Boolean? = null
        var buildingsNode: AccessibilityNodeInfo? = null
        var buildingsChecked: Boolean? = null
        var closeNode: AccessibilityNodeInfo? = null
        var layersAt = -1
        var trafficAt = -1
        var buildingsAt = -1
        var closeAt = -1
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty() && visited < MAX_SCAN_NODES) {
            val (node, depth) = stack.removeLast()
            visited++
            try {
                val desc = node.contentDescription?.toString()
                val text = node.text?.toString()
                if (!desc.isNullOrBlank() || !text.isNullOrBlank()) hasContent = true
                if (layersNode == null && LayersLabels.matches(desc, text, LayersLabels.LAYERS)) {
                    layersNode = node
                    layersAt = visited
                }
                if (LayersLabels.matches(desc, text, LayersLabels.TRAFFIC) && node.isCheckable) {
                    if (trafficNode == null) {
                        trafficNode = node
                        trafficChecked = node.isChecked
                        trafficAt = visited
                    }
                }
                if (LayersLabels.matches(desc, text, LayersLabels.BUILDINGS) && node.isCheckable) {
                    if (buildingsNode == null) {
                        buildingsNode = node
                        buildingsChecked = node.isChecked
                        buildingsAt = visited
                    }
                }
                if (closeNode == null && LayersLabels.matches(desc, text, LayersLabels.CLOSE_MENU)) {
                    closeNode = node
                    closeAt = visited
                }
                // Early stop. The Layers menu is its own dialog window, so an active window that
                // shows the Layers button has no menu open: nothing else in it matters. In the
                // menu window, both check-boxes plus Close is everything the state machine reads.
                if (layersNode != null && trafficNode == null && buildingsNode == null && closeNode == null) break
                if (trafficNode != null && buildingsNode != null && closeNode != null) break
                if (depth < MAX_SCAN_DEPTH) {
                    val count = node.childCount
                    for (i in count - 1 downTo 0) {
                        val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                        stack.addLast(child to (depth + 1))
                    }
                }
            } catch (_: Throwable) {
                // A node can disappear while the UI updates; keep reading the rest of the tree.
            }
        }
        val snapshot = LayersSnapshot(
            mapsVisible = true,
            hasContent = hasContent,
            layersButton = layersNode != null,
            traffic = trafficChecked,
            buildings = buildingsChecked,
            closeMenu = closeNode != null
        )
        val t2 = SystemClock.uptimeMillis()
        if (t2 - t0 >= SLOW_SCAN_LOG_MS) {
            Log.i(TAG, "scan ${t2 - t0} ms (root ${t1 - t0}, tree ${t2 - t1}, $visited nodes; at layers=$layersAt traffic=$trafficAt buildings=$buildingsAt close=$closeAt)")
        }
        return ScanResult(snapshot, layersNode, trafficNode, buildingsNode, closeNode, pick.active)
    }

    private fun packageOf(node: AccessibilityNodeInfo): String? =
        runCatching { node.packageName?.toString() }.getOrNull()

    /**
     * Picks the Google Maps node tree to read. The active window is used whenever it belongs to
     * Google Maps. If the active-window lookup comes back empty or with another app's window,
     * the interactive-window list (flagRetrieveInteractiveWindows) is checked for a Google Maps
     * application window: one that is itself the active/focused window is treated as the active
     * tree (covers a transient null from rootInActiveWindow), and with [allowBackgroundMaps] a
     * merely visible Maps window is used too so a Layers sheet that was opened can still be
     * closed. Every window is package-checked first; no other app's content is read or touched.
     */
    private fun pickRoot(allowBackgroundMaps: Boolean): RootPick {
        val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
        if (activeRoot != null && packageOf(activeRoot) == LayersLabels.MAPS_PACKAGE) {
            return RootPick(activeRoot, true)
        }
        val wins = runCatching { windows }.getOrNull() ?: return RootPick(null, false)
        var focused: AccessibilityNodeInfo? = null
        var top: AccessibilityNodeInfo? = null
        var topLayer = Int.MIN_VALUE
        for (w in wins) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val r = runCatching { w.root }.getOrNull() ?: continue
            if (packageOf(r) != LayersLabels.MAPS_PACKAGE) continue
            if (focused == null && (w.isActive || w.isFocused)) focused = r
            val layer = runCatching { w.layer }.getOrDefault(Int.MIN_VALUE)
            if (top == null || layer > topLayer) {
                top = r
                topLayer = layer
            }
        }
        if (focused != null) return RootPick(focused, true)
        return RootPick(if (allowBackgroundMaps) top else null, false)
    }

    /**
     * Presses a node through its accessibility action when possible; some Maps controls are
     * custom views that only respond to touch, so a single tap gesture at the node centre is the
     * fallback (and the retry when a click did not change the check-box).
     */
    private fun clickNode(node: AccessibilityNodeInfo?, preferGesture: Boolean): Boolean {
        if (node == null) return false
        if (!preferGesture && accessibilityClick(node)) return true
        return gestureTap(node)
    }

    /**
     * Presses a node through its accessibility action only. Safe for a Maps window that is not
     * in front (no touch gesture is injected into whatever window is actually on top).
     */
    private fun accessibilityClick(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        val clickable = runCatching { node.isClickable && node.isEnabled }.getOrDefault(false)
        if (!clickable) return false
        return runCatching { node.performAction(AccessibilityNodeInfo.ACTION_CLICK) }.getOrDefault(false)
    }

    private fun gestureTap(node: AccessibilityNodeInfo): Boolean {
        return try {
            val r = Rect()
            node.getBoundsInScreen(r)
            if (r.width() <= 0 || r.height() <= 0) return false
            if (r.left < 0 || r.top < 0 || r.right > MAX_COORD || r.bottom > MAX_COORD) return false
            val path = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, TAP_MS))
                .build()
            dispatchGesture(gesture, null, null)
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val TAG = "MapsLayersAccess"
        /** Returned once the job has fully aborted and put Maps back (helper may fall back). */
        private const val TIMEOUT_RESULT = "error: timed out waiting for Google Maps"
        /** Returned when the job could not be confirmed finished (helper must not fall back). */
        private const val STUCK_RESULT = "error: shortcut stopped responding"
        private const val MIN_TIMEOUT_MS = 1000L
        private const val MAX_TIMEOUT_MS = 15000L
        private const val COMPLETION_GRACE_MS = 2000L
        private const val CANCEL_GRACE_MS = 1500L
        private const val POLL_MS = 35L
        private const val TAP_MS = 40L
        private const val MAX_SCAN_NODES = 2500
        private const val MAX_SCAN_DEPTH = 80
        private const val MAX_COORD = 10000
        private const val SLOW_SCAN_LOG_MS = 120L
        private const val NO_MAPS_LOG_MS = 1200L
        private const val NO_MAPS_TIMEOUT_MS = 3500L

        // Bounded waits: the menu normally appears/changes in a few dozen milliseconds, so these
        // are only ceilings for a slow cold start or a swallowed tap.
        private const val NO_LAYERS_SETTLE_MS = 2200L
        private const val OPEN_MENU_RETRY_MS = 550L
        private const val OPEN_MENU_TIMEOUT_MS = 2200L
        private const val TOGGLE_SETTLE_MS = 850L
        private const val CLOSE_MENU_WAIT_MS = 600L
        private const val CLOSE_BACK_WAIT_MS = 550L
        private const val ABORT_MAX_MS = 1600L
        private const val ABORT_RETRY_MS = 450L
        private const val ABORT_BACK_WAIT_MS = 450L
        private const val ABORT_GRACE_MS = 600L

        @Volatile
        private var active: MapsLayersAccessibilityService? = null

        private val binder = object : IMapsLayersAutomation.Stub() {
            override fun runLayers(timeoutMs: Long): String {
                val svc = active ?: return LayersResult.UNAVAILABLE
                return svc.runLayersRequest(timeoutMs)
            }

            override fun cancelLayers() {
                active?.requestCancel()
            }
        }

        /** Binder for the helper, or null when the shortcut is not switched on/connected. */
        fun automationBinder(): IBinder? = if (active != null) binder else null

        /**
         * Called when a ride's teardown has finished releasing the helper. Any cancel grace still
         * pending was for that ride's late calls; a ride started right afterwards is a new session
         * and its Layers check must run normally (the helper already stopped the old job).
         */
        fun clearCancelGrace() {
            val svc = active ?: return
            svc.main.post { svc.cancelGraceUntil = 0L }
        }

        /** True when the rider has enabled this service in Android's Accessibility settings. */
        fun isEnabled(context: Context): Boolean {
            val enabled = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull() ?: return false
            val target = ComponentName(context, MapsLayersAccessibilityService::class.java)
            return enabled.split(':').mapNotNull { ComponentName.unflattenFromString(it) }.any { it == target }
        }
    }
}
