package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ui.theme.NotificationSound

class NotificationHelper(private val context: Context) {

    private fun channelIdFor(sound: NotificationSound): String = "nexo_messages_${sound.key}"

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        NotificationSound.entries.forEach { sound ->
            val id = channelIdFor(sound)
            val importance = if (sound == NotificationSound.SILENT) {
                NotificationManager.IMPORTANCE_LOW
            } else {
                NotificationManager.IMPORTANCE_HIGH
            }
            val channel = NotificationChannel(
                id,
                "Mensajes (${sound.label})",
                importance
            ).apply {
                description = "Notificaciones de chat de Nexo con sonido ${sound.label}"
                enableVibration(sound != NotificationSound.SILENT)
                if (sound == NotificationSound.SILENT) {
                    setSound(null, null)
                } else {
                    val uri = soundUriFor(sound)
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    setSound(uri, attrs)
                }
            }
            manager.createNotificationChannel(channel)
        }

        val callChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Llamadas y videollamadas",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Avisos de llamadas entrantes de voz y video en Nexo"
            enableVibration(true)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE), attrs)
        }
        manager.createNotificationChannel(callChannel)
    }

    private fun soundUriFor(sound: NotificationSound) = when (sound) {
        NotificationSound.DEFAULT -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        NotificationSound.CRYSTAL -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        NotificationSound.AURORA -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        NotificationSound.BRIEF -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        NotificationSound.SILENT -> null
    }

    fun previewSound(sound: NotificationSound) {
        if (sound == NotificationSound.SILENT) return
        runCatching {
            val uri = when (sound) {
                NotificationSound.DEFAULT -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                NotificationSound.CRYSTAL -> RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_NOTIFICATION)
                NotificationSound.AURORA -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                NotificationSound.BRIEF -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                NotificationSound.SILENT -> null
            } ?: return
            val ringtone = RingtoneManager.getRingtone(context, uri)
            ringtone?.play()
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                runCatching { if (ringtone?.isPlaying == true) ringtone.stop() }
            }, 900L)
        }
    }

    fun showMessageNotification(
        title: String,
        body: String,
        sound: NotificationSound,
        vibration: Boolean,
        notificationId: Int
    ) {
        if (!hasNotificationPermission()) return
        ensureChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelIdFor(sound))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (!vibration) {
            builder.setVibrate(longArrayOf(0L))
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun showIncomingCallNotification(
        callerName: String,
        isVideo: Boolean,
        notificationId: Int
    ) {
        if (!hasNotificationPermission()) return
        ensureChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val label = if (isVideo) "Videollamada entrante de $callerName" else "Llamada entrante de $callerName"
        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Nexo")
            .setContentText(label)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    companion object {
        const val CHANNEL_CALLS = "nexo_calls_channel"
    }
}
