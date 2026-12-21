package com.garam.shared.notification

import android.R
import android.app.NotificationManager
import androidx.compose.ui.graphics.Color
import com.tweener.alarmee.channel.AlarmeeNotificationChannel
import com.tweener.alarmee.configuration.AlarmeeAndroidPlatformConfiguration
import com.tweener.alarmee.configuration.AlarmeePlatformConfiguration

actual fun createAlarmeePlatformConfiguration(): AlarmeePlatformConfiguration =
    AlarmeeAndroidPlatformConfiguration(
        notificationIconResId = R.drawable.ic_notification_overlay,
        notificationIconColor = Color.Red, // Defaults to Color.Transparent is not specified
        useExactScheduling = true, // Enable exact alarm scheduling for more precise timing (Android 12+, requires SCHEDULE_EXACT_ALARM permission)
        notificationChannels = listOf(
            AlarmeeNotificationChannel(
                id = "Todo ChannelId",
                name = "Todo notifications",
                importance = NotificationManager.IMPORTANCE_HIGH,
            ),
            AlarmeeNotificationChannel(
                id = "Plan ChannelId",
                name = "Plan notifications",
                importance = NotificationManager.IMPORTANCE_HIGH,
            ),
        )
    )
