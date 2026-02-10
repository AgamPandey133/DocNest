package com.docnest.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class DocNestApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val transferChannel = NotificationChannel(
                CHANNEL_TRANSFERS,
                "File Transfers & Processing",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress for background uploads, downloads, and PDF jobs"
            }
            manager.createNotificationChannel(transferChannel)
        }
    }

    companion object {
        const val CHANNEL_TRANSFERS = "docnest_transfers"
    }
}
