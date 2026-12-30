package com.tailgunner450.app

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import rikka.shizuku.Shizuku

/** Where the rider is in the Shizuku setup, in order: install -> start -> allow -> ready. */
enum class ShizukuStep { NOT_INSTALLED, STOPPED, PERMISSION_NEEDED, READY }

/** The one thing the rider has to do next. */
enum class ShizukuAction { GET_SHIZUKU, OPEN_SHIZUKU, ALLOW, NONE }

/** Copy and next action for the setup card at each step (pure, unit-tested in ShizukuGuideTest). */
data class ShizukuGuide(
    val title: String,
    val detail: String,
    val actionLabel: String,
    val action: ShizukuAction
)

/**
 * Observable Shizuku availability. Shizuku (started once per reboot via ADB or root) provides the
 * shell-privileged helper process that owns the hidden display and the phone-panel switch.
 *
 * It cannot be embedded in this app: Shizuku's server has to be started through ADB (wireless
 * debugging) or root, so the app walks the rider through the four steps instead, with one clear
 * action for the step they are on.
 */
object ShizukuBridge {
    private const val REQUEST_CODE = 0x5A17
    const val PACKAGE = "moe.shizuku.privileged.api"

    private val _step = MutableStateFlow(ShizukuStep.NOT_INSTALLED)
    val step: StateFlow<ShizukuStep> = _step

    /** True after Shizuku's permission popup was declined, until the next attempt or a grant. */
    private val _denied = MutableStateFlow(false)
    val denied: StateFlow<Boolean> = _denied

    private var appContext: Context? = null
    private var installed = false

    private val binderReceived = Shizuku.OnBinderReceivedListener { refresh() }
    private val binderDead = Shizuku.OnBinderDeadListener { refresh() }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        _denied.value = grantResult != PackageManager.PERMISSION_GRANTED
        refresh()
    }

    fun install(context: Context) {
        if (installed) return
        installed = true
        appContext = context.applicationContext
        runCatching {
            Shizuku.addBinderReceivedListener(binderReceived)
            Shizuku.addBinderDeadListener(binderDead)
            Shizuku.addRequestPermissionResultListener(permissionResult)
        }
        refresh()
    }

    fun refresh() {
        val ctx = appContext
        val pkgInstalled = ctx != null && runCatching {
            ctx.packageManager.getPackageInfo(PACKAGE, 0) != null
        }.getOrDefault(false)
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = alive && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val next = stepFor(pkgInstalled, alive, granted)
        _step.value = next
        if (next != ShizukuStep.PERMISSION_NEEDED) _denied.value = false
    }

    /** True when both Shizuku and this app's permission are ready. */
    fun ready(): Boolean = runCatching {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun requestPermission() {
        refresh()
        if (_step.value != ShizukuStep.PERMISSION_NEEDED) return
        _denied.value = false
        runCatching { Shizuku.requestPermission(REQUEST_CODE) }
    }

    fun stepFor(installed: Boolean, running: Boolean, granted: Boolean): ShizukuStep = when {
        !installed -> ShizukuStep.NOT_INSTALLED
        !running -> ShizukuStep.STOPPED
        !granted -> ShizukuStep.PERMISSION_NEEDED
        else -> ShizukuStep.READY
    }

    fun guide(step: ShizukuStep, denied: Boolean = false): ShizukuGuide = when (step) {
        ShizukuStep.NOT_INSTALLED -> ShizukuGuide(
            title = "Install Shizuku",
            detail = "Shizuku is a free helper app. It gives TailGunner a hidden display so Google Maps can be drawn for the dash. No root needed.",
            actionLabel = "Get Shizuku",
            action = ShizukuAction.GET_SHIZUKU
        )
        ShizukuStep.STOPPED -> ShizukuGuide(
            title = "Start Shizuku",
            detail = "Open Shizuku and tap Start. First time: turn on Developer options → Wireless debugging, then tap Pairing in Shizuku. After a reboot, open Shizuku and tap Start again.",
            actionLabel = "Open Shizuku",
            action = ShizukuAction.OPEN_SHIZUKU
        )
        ShizukuStep.PERMISSION_NEEDED -> ShizukuGuide(
            title = if (denied) "Permission declined" else "Allow TailGunner",
            detail = if (denied) {
                "Tap Try again. If no popup appears, open Shizuku → TailGunner and allow it there."
            } else {
                "Tap Allow when Shizuku asks whether TailGunner may use it."
            },
            actionLabel = if (denied) "Try again" else "Allow access",
            action = ShizukuAction.ALLOW
        )
        ShizukuStep.READY -> ShizukuGuide(
            title = "Shizuku is ready",
            detail = "Shizuku is running and TailGunner is allowed. It powers the hidden Maps display, the phone-panel switch and Ride Lock.",
            actionLabel = "Ready",
            action = ShizukuAction.NONE
        )
    }
}
