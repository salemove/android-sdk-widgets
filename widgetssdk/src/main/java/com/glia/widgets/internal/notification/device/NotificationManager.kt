package com.glia.widgets.internal.notification.device

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.annotation.StringRes
import com.glia.widgets.R
import com.glia.widgets.core.notification.NotificationRemovalService
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.TAG
import com.glia.widgets.internal.notification.NotificationFactory
import com.glia.widgets.internal.notification.areNotificationsEnabledForChannel
import com.glia.widgets.internal.notification.domain.CallNotification

internal class NotificationManager(
    private val applicationContext: Application,
) : INotificationManager {
    private val notificationManager: NotificationManager by lazy {
        applicationContext.getSystemService(NotificationManager::class.java)
    }

    val notificationRemovalServiceIntent: Intent by lazy {
        Intent(applicationContext, NotificationRemovalService::class.java)
    }

    init {
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        createCallChannel()
    }

    private fun createCallChannel() = createChannelIfDoesNotExist(
        NotificationFactory.NOTIFICATION_CALL_CHANNEL_ID,
        R.string.android_notification_audio_call_channel_name,
        /* Call notification importance should have the possible highest value,
        because it shows the ongoing audio/video streaming and it is preferable to be as high as possible in notifications list */
        NotificationManager.IMPORTANCE_HIGH
    )

    override fun createSecureMessagingChannel() = createChannelIfDoesNotExist(
        NotificationFactory.NOTIFICATION_SECURE_MESSAGING_CHANNEL_ID,
        R.string.android_notification_secure_messaging_channel_name,
        NotificationManager.IMPORTANCE_HIGH
    )

    override fun createInteractionChannel() = createChannelIfDoesNotExist(
        NotificationFactory.NOTIFICATION_INTERACTION_CHANNEL_ID,
        R.string.android_notification_interaction_channel_name,
        NotificationManager.IMPORTANCE_HIGH
    )

    private fun createChannelIfDoesNotExist(id: String, @StringRes nameRes: Int, importance: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager.getNotificationChannel(id) == null) {
            notificationManager.createNotificationChannel(
                NotificationChannel(id, applicationContext.getString(nameRes), importance)
            )
        }
    }

    override fun startCallService(call: CallNotification, usesMicrophone: Boolean, usesCamera: Boolean): Boolean =
        CallForegroundService.start(applicationContext, call, usesMicrophone, usesCamera)

    override fun showCallNotification(call: CallNotification) {
        notificationManager.notify(NotificationFactory.CALL_NOTIFICATION_ID, NotificationFactory.createCallNotification(applicationContext, call))
    }

    override fun startNotificationRemovalService() {
        // If this service is not already running, it will be instantiated and started (creating a process for it if needed);
        // if it is running then it remains running.
        try {
            applicationContext.startService(notificationRemovalServiceIntent)
        } catch (error: Throwable) {
            // Above code is known to throw an error if app is in background
            Logger.e(TAG, "Failed to launch 'NotificationRemovalService'", error)
        }
    }

    override fun removeCallNotification() {
        CallForegroundService.stop(applicationContext)
        notificationManager.cancel(NotificationFactory.CALL_NOTIFICATION_ID)
        applicationContext.stopService(notificationRemovalServiceIntent)
    }

    override fun showSecureMessageNotification(content: String, contentIntent: PendingIntent) {
        if (areNotificationsEnabledForChannel(NotificationFactory.NOTIFICATION_SECURE_MESSAGING_CHANNEL_ID)) {
            notificationManager.notify(
                NotificationFactory.SECURE_MESSAGING_NOTIFICATION_ID,
                NotificationFactory.createSecureMessagingNotification(
                    applicationContext,
                    content,
                    contentIntent
                )
            )
        }
    }

    override fun showInteractionNotification(content: String, contentIntent: PendingIntent) {
        if (areNotificationsEnabledForChannel(NotificationFactory.NOTIFICATION_INTERACTION_CHANNEL_ID)) {
            notificationManager.notify(
                NotificationFactory.INTERACTION_NOTIFICATION_ID,
                NotificationFactory.createInteractionNotification(applicationContext, content, contentIntent)
            )
        }
    }

    override fun removeMessageNotifications() {
        notificationManager.cancel(NotificationFactory.SECURE_MESSAGING_NOTIFICATION_ID)
        notificationManager.cancel(NotificationFactory.INTERACTION_NOTIFICATION_ID)
    }

    private fun areNotificationsEnabledForChannel(id: String) = applicationContext.areNotificationsEnabledForChannel(id)
}
