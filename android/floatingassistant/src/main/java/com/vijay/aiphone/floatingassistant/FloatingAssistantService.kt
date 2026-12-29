package com.vijay.aiphone.floatingassistant

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import com.vijay.aiphone.core.model.AppError
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.contract.FloatingOverlayController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional draggable floating assistant bubble with accessible hide/stop control and
 * battery-conscious lifecycle. Requires explicit SYSTEM_ALERT_WINDOW user grant.
 */
class FloatingAssistantService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always call startForeground() first when launched via startForegroundService()
        // to avoid ForegroundServiceDidNotStartInTimeException on Android 8+.
        startOverlayNotification()

        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            removeBubble()
            FloatingOverlayStateHolder.setRunning(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        if (bubbleView == null) {
            windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 24
                y = 320
            }

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(24, 18, 20, 18)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 64f
                    setColor(Color.parseColor("#E60E162B"))
                    setStroke(2, Color.parseColor("#FF3B82F6"))
                }
            }

            val orbLabel = TextView(this).apply {
                text = "V"
                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding(0, 0, 18, 0)
                contentDescription = "Open VIJAY AI PHONE"
                setOnClickListener {
                    packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        startActivity(launch)
                    }
                }
            }

            val closeBtn = TextView(this).apply {
                text = "×"
                textSize = 18f
                setTextColor(Color.parseColor("#FF94A3B8"))
                contentDescription = "Hide and stop floating assistant"
                setOnClickListener {
                    stopSelf()
                }
            }

            container.addView(orbLabel)
            container.addView(closeBtn)

            val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
            var startX = 0
            var startY = 0
            var touchX = 0f
            var touchY = 0f
            var dragging = false
            container.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        dragging = false
                        false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                            dragging = true
                        }
                        if (dragging) {
                            params.x = startX + dx
                            params.y = startY + dy
                            try {
                                windowManager?.updateViewLayout(container, params)
                            } catch (_: Exception) {
                            }
                        }
                        dragging
                    }
                    MotionEvent.ACTION_UP -> {
                        val wasDragging = dragging
                        dragging = false
                        wasDragging
                    }
                    else -> false
                }
            }

            bubbleView = container
            windowManager?.addView(container, params)
        }
        FloatingOverlayStateHolder.setRunning(true)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        removeBubble()
        FloatingOverlayStateHolder.setRunning(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun removeBubble() {
        bubbleView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        bubbleView = null
    }

    private fun startOverlayNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Floating Assistant Bubble",
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)

        val stopIntent = Intent(this, FloatingAssistantService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            202,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("VIJAY AI floating bubble active")
            .setContentText("Tap Stop to close the overlay and save battery.")
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .setOngoing(true)
            .build()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "vijay_floating_assistant_channel"
        const val NOTIFICATION_ID = 4202
        const val ACTION_STOP = "com.vijay.aiphone.action.STOP_FLOATING_ASSISTANT"
    }
}

object FloatingOverlayStateHolder {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }
}

@Singleton
class AndroidFloatingOverlayController @Inject constructor(
    @ApplicationContext private val context: Context,
) : FloatingOverlayController {

    override val isRunning: StateFlow<Boolean> = FloatingOverlayStateHolder.isRunning

    override fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    override fun startOverlay(): AppResult<Unit> {
        if (!canDrawOverlays()) {
            return AppResult.Failure(
                AppError.PermissionDenied(
                    "SYSTEM_ALERT_WINDOW",
                    "Grant 'Display over other apps' permission in Settings to enable the floating bubble.",
                ),
            )
        }
        return try {
            val intent = Intent(context, FloatingAssistantService::class.java)
            context.startForegroundService(intent)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            // Handles ForegroundServiceStartNotAllowedException on Android 12+ (API 31+)
            // and IllegalStateException when background-restricted (e.g., MIUI battery saver).
            FloatingOverlayStateHolder.setRunning(false)
            AppResult.Failure(
                AppError.PlatformFailure(
                    "Unable to start floating bubble right now (${e.javaClass.simpleName}). Open the app and try again.",
                    e.javaClass.simpleName,
                ),
            )
        }
    }

    override fun stopOverlay() {
        try {
            val intent = Intent(context, FloatingAssistantService::class.java).apply {
                action = FloatingAssistantService.ACTION_STOP
            }
            context.stopService(intent)
        } catch (_: Exception) {
        } finally {
            FloatingOverlayStateHolder.setRunning(false)
        }
    }
}
