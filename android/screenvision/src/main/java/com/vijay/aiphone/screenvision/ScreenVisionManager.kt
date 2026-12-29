package com.vijay.aiphone.screenvision

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.vijay.aiphone.domain.contract.ScreenVisionController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Visible foreground service skeleton for user-authorized MediaProjection screen vision sessions.
 * - Never captures silently without explicit MediaProjection consent.
 * - Displays an ongoing visible capture indicator with a Stop action.
 * - Respects FLAG_SECURE windows enforced by Android.
 */
class ScreenVisionForegroundService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_CAPTURE) {
            ScreenVisionStateHolder.setCapturing(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        val notification = buildCaptureNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        ScreenVisionStateHolder.setCapturing(true)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        ScreenVisionStateHolder.setCapturing(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Screen Vision Active Session",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Visible indicator shown only while user-authorized Screen Vision is active."
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildCaptureNotification(): Notification {
        val stopIntent = Intent(this, ScreenVisionForegroundService::class.java).apply {
            action = ACTION_STOP_CAPTURE
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("VIJAY AI Screen Vision active")
            .setContentText("Screen capture is user-authorized. Tap Stop to end immediately.")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "vijay_screen_vision_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_STOP_CAPTURE = "com.vijay.aiphone.action.STOP_SCREEN_VISION"
    }
}

object ScreenVisionStateHolder {
    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()
    fun setCapturing(active: Boolean) {
        _isCapturing.value = active
    }
}

@Singleton
class MediaProjectionScreenVisionController @Inject constructor(
    @ApplicationContext private val context: Context,
) : ScreenVisionController {
    override val isCapturing: StateFlow<Boolean> = ScreenVisionStateHolder.isCapturing

    override fun stopSession() {
        try {
            val stopIntent = Intent(context, ScreenVisionForegroundService::class.java).apply {
                action = ScreenVisionForegroundService.ACTION_STOP_CAPTURE
            }
            context.stopService(stopIntent)
        } catch (_: Exception) {
            // Ensure state reflects stop request safely even if service was already torn down.
        } finally {
            ScreenVisionStateHolder.setCapturing(false)
        }
    }

    override fun statusSummary(): String = if (isCapturing.value) {
        "Screen Vision foreground indicator is active."
    } else {
        "Coming Soon: Full MediaProjection capture and OCR are disabled in V1.0. No screens are captured or uploaded."
    }
}
