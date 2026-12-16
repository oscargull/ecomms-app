package com.cursoserbatic.proyecto.ecomms.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.cursoserbatic.proyecto.ecomms.android.api.ApiCallback
import com.cursoserbatic.proyecto.ecomms.android.api.ApiResponse
import com.cursoserbatic.proyecto.ecomms.android.api.RetrofitClient
import com.cursoserbatic.proyecto.ecomms.android.api.UserTokenRequest
import com.cursoserbatic.proyecto.ecomms.android.utils.SessionManager
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "FCMService"
        private const val CHANNEL_ID = "default_channel"
        private const val CHANNEL_NAME = "Default Notifications"
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        Log.d(TAG, "=== Message received ===")
        Log.d(TAG, "From: ${remoteMessage.from}")
        Log.d(TAG, "Has notification payload: ${remoteMessage.notification != null}")
        Log.d(TAG, "Has data payload: ${remoteMessage.data.isNotEmpty()}")

        val data = remoteMessage.data
        var title: String? = null
        var body: String? = null

        // Check if message contains a notification payload
        val notification = remoteMessage.notification
        if (notification != null) {
            title = notification.title
            body = notification.body

            Log.d(TAG, "Notification Title: $title")
            Log.d(TAG, "Notification Body: $body")
        }

        // Check if message contains a data payload (fallback or additional data)
        if (data.isNotEmpty()) {
            Log.d(TAG, "Message data payload: $data")

            // Use data payload if notification payload is not available
            if (title == null) {
                title = data["title"]
            }
            if (body == null) {
                body = data["body"]
            }
        }

        // Send notification if we have title and body
        if (title != null && body != null) {
            Log.d(TAG, "Sending notification: title=$title, body=$body")
            sendNotification(title, body, data)
        } else {
            Log.w(TAG, "No title or body found, cannot send notification")
        }
    }

    override fun onNewToken(token: String) {
        Log.d(TAG, "Refreshed FCM token")

        // Send token to server
        sendTokenToServer(token)
    }

    /**
     * Envía el token FCM al backend cuando se refresca
     */
    private fun sendTokenToServer(token: String) {
        val sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn()) {
            Log.d(TAG, "Usuario no logueado, el token se registrará después del login")
            return
        }

        val accessToken = sessionManager.getAccessToken()
        if (accessToken == null) {
            Log.w(TAG, "No se puede registrar token: accessToken es null")
            return
        }

        // userId es opcional, se obtiene del JWT en el backend
        val request = UserTokenRequest(
            userId = null, // userId se obtiene del JWT
            fcmToken = token,
            deviceType = "android",
            deviceName = Build.MODEL
        )

        Log.d(TAG, "Registrando token FCM refrescado")
        RetrofitClient.registerUserToken(
            request,
            accessToken,
            object : ApiCallback<ApiResponse> {
                override fun onSuccess(result: ApiResponse?) {
                    Log.d(TAG, "Token registrado: ${result?.message ?: "exitoso"}")
                }

                override fun onError(error: String) {
                    Log.e(TAG, "Error al registrar token FCM: $error")
                }
            }
        )
    }

    private fun sendNotification(title: String, messageBody: String, data: Map<String, String>?) {
        Log.d(TAG, "=== Creating notification ===")
        Log.d(TAG, "Title: $title")
        Log.d(TAG, "Body: $messageBody")

        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)

        // Add data to intent if available
        data?.forEach { (key, value) -> intent.putExtra(key, value) }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val defaultSoundUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        // Create notification channel for Android O and above (must be done before building notification)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            var channel = notificationManager.getNotificationChannel(CHANNEL_ID)
            if (channel == null) {
                Log.d(TAG, "Creating notification channel: $CHANNEL_ID")
                channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                )
                channel.description = "Notifications for app updates and alerts"
                channel.enableVibration(true)
                channel.vibrationPattern = longArrayOf(1000, 1000, 1000)
                channel.enableLights(true)
                channel.setShowBadge(true)
                notificationManager.createNotificationChannel(channel)
                Log.d(TAG, "Notification channel created")
            } else {
                Log.d(TAG, "Notification channel already exists")
            }
        }

        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(messageBody)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(1000, 1000, 1000))

        // Add big text style for longer messages
        if (messageBody.length > 40) {
            notificationBuilder.setStyle(NotificationCompat.BigTextStyle().bigText(messageBody))
        }

        val notificationId = System.currentTimeMillis().toInt()
        notificationManager.notify(notificationId, notificationBuilder.build())
        Log.d(TAG, "✅ Notification sent with ID: $notificationId")
    }
}
