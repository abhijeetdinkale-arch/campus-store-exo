package com.campus.exo.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * Notification channel setup and FCM/local notification bridge.
 * `google-services` is optional at build time so local builds succeed without `google-services.json`.
 */
object NotificationHelper {

    const val CHANNEL_CHAT_OFFERS = "campus_chat_offers"
    const val CHANNEL_LISTING_ALERTS = "campus_listing_alerts"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val chatChannel = NotificationChannel(
            CHANNEL_CHAT_OFFERS,
            "Campus Chats & Offers",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "New buyer/seller messages, offers, and handoff alerts"
        }
        val alertsChannel = NotificationChannel(
            CHANNEL_LISTING_ALERTS,
            "Listing & Moderation Updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Vendor payment approvals and wishlist item alerts"
        }
        manager.createNotificationChannels(listOf(chatChannel, alertsChannel))
    }

    fun showChatNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
    ) {
        val builder = NotificationCompat.Builder(context, CHANNEL_CHAT_OFFERS)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
