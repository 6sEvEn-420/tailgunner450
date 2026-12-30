package com.tailgunner450.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/**
 * Simulates an incoming / ongoing call with real call-category notifications from this app, so the
 * whole chain (notification -> call pill on the dash -> stick answer/decline) can be tried without
 * a second phone. Only notifications created here are ever cancelled here.
 */
object TestCalls {
    private const val CHANNEL = "test_calls"
    private const val ID_RINGING = 73
    private const val ID_ONGOING = 74
    const val DEFAULT_CALLER = "Test Rider"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val ch = NotificationChannel(CHANNEL, "Simulated calls", NotificationManager.IMPORTANCE_HIGH)
        ch.description = "Fake incoming calls used to test the dash call card and stick buttons"
        ch.setShowBadge(false)
        nm.createNotificationChannel(ch)
    }

    private fun buildCallNotification(context: Context, title: String, name: String): Notification =
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_dash)
            .setContentTitle(title)
            .setContentText(name)
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()

    fun ringing(context: Context) {
        ensureChannel(context)
        val name = DEFAULT_CALLER
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.cancel(ID_ONGOING)
        nm?.notify(ID_RINGING, buildCallNotification(context, "Incoming call", name))
        CompanionBus.callNotice.value = CallNotice(ringing = true, caller = name, fromSelf = true, at = System.currentTimeMillis())
    }

    fun ongoing(context: Context, caller: String = DEFAULT_CALLER) {
        ensureChannel(context)
        val name = caller.ifBlank { DEFAULT_CALLER }
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.cancel(ID_RINGING)
        nm?.notify(ID_ONGOING, buildCallNotification(context, "Ongoing call", name))
        CompanionBus.callNotice.value = CallNotice(ongoing = true, caller = name, fromSelf = true, at = System.currentTimeMillis())
    }

    fun clear(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.cancel(ID_RINGING)
        nm?.cancel(ID_ONGOING)
        if (CompanionBus.callNotice.value.fromSelf) {
            CompanionBus.callNotice.value = CallNotice()
        }
    }
}
