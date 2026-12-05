package com.example.booking_app.feature.notification.data

import android.util.Log
import com.example.booking_app.BuildConfig
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.runBlocking

@AndroidEntryPoint
class NotificationMessagingService : FirebaseMessagingService() {
    @Inject lateinit var tokens: NotificationTokenCoordinator
    @Inject lateinit var handler: NotificationPushHandler
    override fun onNewToken(token: String) { tokens.requestSync() }
    override fun onMessageReceived(message: RemoteMessage) {
        // A notification block would let the OS bypass the UID/privacy guard in background.
        // The callback already runs on a worker thread. Finish before FCM releases the process.
        val submitted = runBlocking { handler.handle(message.data, message.notification != null) }
        if (BuildConfig.DEBUG) {
            val id = message.data["notificationId"]?.let { tokenHash(it).take(12) } ?: "missing"
            Log.d("NotificationMessaging", "delivery=$id submitted=$submitted")
        }
    }
}
