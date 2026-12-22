package com.maditrade.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.R

object NotificationChannels {
    const val SIGNALS_ID = "maditrade_signals"
    const val MONITOR_ID = "maditrade_monitor"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    SIGNALS_ID,
                    context.getString(R.string.channel_signals_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.channel_signals_desc)
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    MONITOR_ID,
                    context.getString(R.string.channel_monitor_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.channel_monitor_desc)
                }
            )
        }
    }
}
