package com.example.data.firebase

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

object NotificationChannels {
    const val CHANNEL_MESSAGES = "the98_messages"
    const val CHANNEL_GROUPS = "the98_groups"
    const val CHANNEL_CALLS = "the98_calls"
    const val CHANNEL_SOCIAL = "the98_social"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_MESSAGES,
                    "Direct Messages",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifications for new 1:1 chats"
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_GROUPS,
                    "Group Messages",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifications for group chats and communities"
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_CALLS,
                    "Audio & Video Calls",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Incoming and missed call alerts"
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_SOCIAL,
                    "Requests & Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Friend requests, status replies, and security alerts"
                }
            )
            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    fun showLocalNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        chatId: String? = null,
        callId: String? = null
    ) {
        ensureCreated(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!chatId.isNullOrBlank()) putExtra("extra_chat_id", chatId)
            if (!callId.isNullOrBlank()) putExtra("extra_call_id", callId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}

class The98MessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = Firebase.auth.currentUser?.uid ?: return
        serviceScope.launch {
            try {
                val db = FirebaseFirestore.getInstance(
                    applicationContext.getString(R.string.firestore_database_id)
                )
                val deviceId = "${Build.MANUFACTURER}_${Build.MODEL}".replace(Regex("[^a-zA-Z0-9_-]"), "_")
                db.collection("users").document(uid)
                    .collection("devices").document(deviceId)
                    .set(
                        mapOf(
                            "userId" to uid,
                            "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}",
                            "fcmToken" to token,
                            "platform" to "Android ${Build.VERSION.RELEASE}",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
            } catch (e: Exception) {
                Log.e("The98FCM", "Failed to save refreshed FCM token", e)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"] ?: "PRIVATE_MESSAGE"
        val title = data["chatTitle"] ?: data["callerName"] ?: data["fromName"]
            ?: message.notification?.title ?: "THE98 CHAT"
        val body = data["preview"] ?: message.notification?.body ?: "New notification"
        val chatId = data["chatId"]
        val callId = data["callId"]

        val channelId = when (type) {
            "GROUP_MESSAGE", "GROUP_INVITE" -> NotificationChannels.CHANNEL_GROUPS
            "INCOMING_AUDIO_CALL", "INCOMING_VIDEO_CALL", "MISSED_CALL" -> NotificationChannels.CHANNEL_CALLS
            "FRIEND_REQUEST", "STATUS_REPLY", "ACCOUNT_ALERT" -> NotificationChannels.CHANNEL_SOCIAL
            else -> NotificationChannels.CHANNEL_MESSAGES
        }

        val notifId = (chatId ?: callId ?: type).hashCode()
        NotificationChannels.showLocalNotification(
            context = applicationContext,
            channelId = channelId,
            notificationId = notifId,
            title = title,
            body = body,
            chatId = chatId,
            callId = callId
        )
    }
}
