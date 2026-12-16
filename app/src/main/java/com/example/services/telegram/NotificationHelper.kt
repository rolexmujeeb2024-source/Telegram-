package com.example.services.telegram

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    const val CHANNEL_MESSAGES_SOUND = "afgram_messages_sound"
    const val CHANNEL_MESSAGES_SILENT = "afgram_messages_silent"
    const val EXTRA_OPEN_PEER_KIND = "afgram_open_peer_kind"
    const val EXTRA_OPEN_PEER_ID = "afgram_open_peer_id"
    const val EXTRA_OPEN_PEER_HASH = "afgram_open_peer_hash"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        val soundChannel = NotificationChannel(
            CHANNEL_MESSAGES_SOUND,
            context.getString(R.string.app_name) + " Messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Incoming messages and chats"
            setShowBadge(true)
            setSound(soundUri, audioAttrs)
        }

        val silentChannel = NotificationChannel(
            CHANNEL_MESSAGES_SILENT,
            context.getString(R.string.app_name) + " Silent Messages",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Silent message notifications"
            setShowBadge(true)
            setSound(null, null)
        }

        nm.createNotificationChannel(soundChannel)
        nm.createNotificationChannel(silentChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun postMessageNotification(
        context: Context,
        peer: TelegramPeerRef,
        senderTitle: String,
        bodyText: String,
        avatarBitmap: Bitmap?,
        unreadTotalCount: Int,
        soundEnabled: Boolean,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_PEER_KIND, peer.kind.name)
            putExtra(EXTRA_OPEN_PEER_ID, peer.id)
            putExtra(EXTRA_OPEN_PEER_HASH, peer.accessHash)
        }
        val reqCode = peer.key.hashCode()
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val pendingIntent = PendingIntent.getActivity(context, reqCode, intent, pendingFlags)

        val channelId = if (soundEnabled) CHANNEL_MESSAGES_SOUND else CHANNEL_MESSAGES_SILENT
        val largeIcon = avatarBitmap?.let { toCircleBitmap(it) }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(senderTitle.ifBlank { context.getString(R.string.app_name) })
            .setContentText(bodyText.ifBlank { "New message" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText.ifBlank { "New message" }))
            .setPriority(if (soundEnabled) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setNumber(unreadTotalCount.coerceAtLeast(1))
            .setOnlyAlertOnce(false)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }
        if (!soundEnabled) {
            builder.setSilent(true)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(peer.key.hashCode(), builder.build())
        }
    }

    fun cancelForPeer(context: Context, peerKey: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(peerKey.hashCode())
        }
    }

    fun cancelAll(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancelAll()
        }
    }

    private fun toCircleBitmap(src: Bitmap): Bitmap {
        val size = minOf(src.width, src.height).coerceAtLeast(1)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, size, size)
        canvas.drawARGB(0, 0, 0, 0)
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val left = (src.width - size) / 2
        val top = (src.height - size) / 2
        canvas.drawBitmap(src, Rect(left, top, left + size, top + size), rect, paint)
        return out
    }
}
