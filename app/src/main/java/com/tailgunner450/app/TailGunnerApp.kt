package com.tailgunner450.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class TailGunnerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppSettings.init(this)
        ShizukuBridge.install(this)
        createChannels()
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val ride = NotificationChannel("ride", "Ride connection", NotificationManager.IMPORTANCE_LOW)
        ride.description = "Keeps the dash link and navigation projection running while you ride"
        ride.setShowBadge(false)
        nm.createNotificationChannel(ride)
        TestCalls.ensureChannel(this)
    }
}
