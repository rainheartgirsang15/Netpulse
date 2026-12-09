package com.example.notifications

import android.Manifest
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
import com.example.MainActivity
import com.example.R
import com.example.data.model.ServerTargetEntity

class AlertNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_DOWN_ID = "server_down_alerts"
        const val CHANNEL_RECOVERY_ID = "server_recovery_alerts"
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val downChannel = NotificationChannel(
                CHANNEL_DOWN_ID,
                context.getString(R.string.notification_channel_down_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_down_desc)
                enableVibration(true)
                enableLights(true)
            }

            val recoveryChannel = NotificationChannel(
                CHANNEL_RECOVERY_ID,
                context.getString(R.string.notification_channel_recovery_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_recovery_desc)
            }

            manager.createNotificationChannel(downChannel)
            manager.createNotificationChannel(recoveryChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyServerDown(
        server: ServerTargetEntity,
        errorDetail: String,
        soundAndVibrate: Boolean
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("server_id", server.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            server.id.toInt(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "SERVER DOWN: ${server.name}"
        val body = "${server.address} tidak merespons (${errorDetail})"

        val builder = NotificationCompat.Builder(context, CHANNEL_DOWN_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$body\nMetode: ${server.checkMethod.label}"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (!soundAndVibrate) {
            builder.setSilent(true)
        }

        return try {
            NotificationManagerCompat.from(context).notify(
                10_000 + server.id.toInt(),
                builder.build()
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun notifyServerRecovered(
        server: ServerTargetEntity,
        latencyMs: Long?,
        soundAndVibrate: Boolean
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("server_id", server.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            server.id.toInt(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val latencyText = latencyMs?.let { "Latensi ${it}ms" } ?: "Online"
        val title = "Server Pulih: ${server.name}"
        val body = "${server.address} kembali online ($latencyText)"

        val builder = NotificationCompat.Builder(context, CHANNEL_RECOVERY_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (!soundAndVibrate) {
            builder.setSilent(true)
        }

        return try {
            NotificationManagerCompat.from(context).notify(
                20_000 + server.id.toInt(),
                builder.build()
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun sendTestNotification(): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            9999,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DOWN_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Uji Notifikasi NetPulse")
            .setContentText("Notifikasi peringatan server down aktif dan siap digunakan.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(9999, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
