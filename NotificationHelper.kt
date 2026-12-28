package com.msnmessenger.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object NotificationHelper {

    const val CHANNEL_MESSAGES = "msn_messages_high"
    const val CHANNEL_NUDGES = "msn_nudges_urgent"
    const val CHANNEL_SERVICE = "msn_background_service"
    const val SERVICE_NOTIFICATION_ID = 1001
    const val EXTRA_OPEN_CHAT_UID = "extra_open_chat_uid"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Mensajes y guiños",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notificaciones de mensajes nuevos, guiños y solicitudes de amistad"
            enableVibration(true)
        }

        val nudgesChannel = NotificationChannel(
            CHANNEL_NUDGES,
            "Zumbidos MSN",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas inmediatas cuando un contacto te envía un zumbido"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 140, 60, 140, 60, 180)
        }

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            "Conexión en tiempo real",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Mantiene MSN Messenger conectado para recibir mensajes con la app cerrada"
            setShowBadge(false)
        }

        manager.createNotificationChannel(messagesChannel)
        manager.createNotificationChannel(nudgesChannel)
        manager.createNotificationChannel(serviceChannel)
    }

    fun buildServiceNotification(context: Context, username: String): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MSN Messenger conectado")
            .setContentText("@$username activo en tiempo real")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun showAlertNotification(context: Context, alert: GlobalAlert) {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val (channelId, title, body) = when (alert.type) {
            "NUDGE" -> Triple(
                CHANNEL_NUDGES,
                "⚡ ¡Zumbido de ${alert.fromDisplayName}!",
                "Quiere llamar tu atención en MSN Messenger"
            )
            "WINK" -> {
                val wink = WinkCatalog.findById(alert.winkId)
                val label = if (wink != null) "${wink.emoji} ${wink.title}" else "Te envió un guiño"
                Triple(CHANNEL_MESSAGES, alert.fromDisplayName, label)
            }
            "IMAGE" -> Triple(
                CHANNEL_MESSAGES,
                alert.fromDisplayName,
                "📷 Te envió una foto"
            )
            "VIDEO" -> Triple(
                CHANNEL_MESSAGES,
                alert.fromDisplayName,
                "🎥 Te envió un video"
            )
            "FRIEND_REQUEST" -> Triple(
                CHANNEL_MESSAGES,
                "Nueva solicitud de amistad",
                "${alert.fromDisplayName} quiere agregarte en MSN Messenger"
            )
            "FRIEND_ACCEPTED" -> Triple(
                CHANNEL_MESSAGES,
                "Solicitud aceptada",
                "${alert.fromDisplayName} ahora está en tus contactos"
            )
            else -> Triple(
                CHANNEL_MESSAGES,
                alert.fromDisplayName,
                alert.previewText.ifBlank { "Nuevo mensaje en MSN Messenger" }
            )
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (alert.fromUid.isNotBlank() && alert.type != "FRIEND_REQUEST") {
                putExtra(EXTRA_OPEN_CHAT_UID, alert.fromUid)
            }
        }
        val notifId = (alert.id.hashCode() and 0x7FFFFFFF).coerceAtLeast(2000)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (_: SecurityException) {
            // Permiso revocado manualmente
        }
    }
}
