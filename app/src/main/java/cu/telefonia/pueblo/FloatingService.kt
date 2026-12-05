package cu.telefonia.pueblo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings as System_
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import java.util.Locale

fun duration(seconds: Long): String =
    String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)

// Controla la ventanita que queda por encima de las demás aplicaciones
object Overlay {
    var allowed by mutableStateOf(false)
        private set

    fun check(context: Context) {
        allowed = Build.VERSION.SDK_INT < 23 || System_.canDrawOverlays(context)
    }

    fun askPermission(context: Context) {
        if (Build.VERSION.SDK_INT < 23) return
        try {
            context.startActivity(
                Intent(System_.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
            )
        } catch (e: Exception) {
            try {
                context.startActivity(Intent(System_.ACTION_MANAGE_OVERLAY_PERMISSION))
            } catch (ignored: Exception) {
            }
        }
    }

    fun sync(context: Context) {
        val intent = Intent(context, FloatingService::class.java)
        try {
            if (allowed && Nauta.session != null && Settings.floating && !Nauta.windowClosed) {
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
            } else context.stopService(intent)
        } catch (e: Exception) {
            // Android no deja iniciarla con la app en segundo plano; se reintenta al volver
        }
    }
}

class FloatingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var window: View? = null
    private lateinit var title: TextView
    private lateinit var connected: TextView
    private lateinit var remaining: TextView
    private lateinit var toggle: TextView
    private var small = false

    private val tick = object : Runnable {
        override fun run() {
            if (Nauta.session == null || !Settings.floating || Nauta.windowClosed) {
                stopSelf()
                return
            }
            val now = java.lang.System.currentTimeMillis()
            val time = duration(((now - Nauta.since) / 1000).coerceAtLeast(0))
            title.text = if (small) time else "Nauta Hogar"
            connected.text = "Conectado: $time"
            remaining.text = "Restante: " + (Nauta.secondsLeft(now)?.let { duration(it) } ?: "sin dato")
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try {
            foreground()
            Settings.load(applicationContext)
            Nauta.restore(applicationContext)
            show()
            handler.post(tick)
        } catch (e: Exception) {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    @Suppress("DEPRECATION")
    private fun foreground() {
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("nauta", "Sesión Nauta", NotificationManager.IMPORTANCE_LOW))
            Notification.Builder(this, "nauta")
        } else Notification.Builder(this)
        val open = android.app.PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            if (Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0
        )
        val notice = builder.setSmallIcon(R.drawable.ic_launcher).setContentTitle("Sesión Nauta Hogar activa")
            .setContentIntent(open).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, notice)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun label(size: Float, color: Int) = TextView(this).apply {
        textSize = size
        setTextColor(color)
    }

    @Suppress("DEPRECATION")
    private fun show() {
        val manager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        title = label(13f, Ink.toArgb()).apply { typeface = Typeface.DEFAULT_BOLD }
        connected = label(12f, Mint.toArgb())
        remaining = label(12f, Sun.toArgb())
        toggle = label(20f, Ink.toArgb()).apply {
            text = "–"
            setPadding(dp(14), 0, dp(8), 0)
            setOnClickListener {
                small = !small
                text = if (small) "+" else "–"
                connected.visibility = if (small) View.GONE else View.VISIBLE
                remaining.visibility = connected.visibility
                handler.removeCallbacks(tick)
                handler.post(tick)
            }
        }
        val close = label(20f, Ink.toArgb()).apply {
            text = "×"
            setPadding(dp(8), 0, dp(2), 0)
            setOnClickListener {
                Nauta.closeWindow(true)
                stopSelf()
            }
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(4), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(Card.toArgb())
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Mint.toArgb())
            }
            val head = LinearLayout(this@FloatingService).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(title, LinearLayout.LayoutParams(0, -2, 1f))
                addView(toggle)
                addView(close)
            }
            addView(head, LinearLayout.LayoutParams(-1, -2))
            addView(connected)
            addView(remaining)
        }
        val params = WindowManager.LayoutParams(
            -2, -2,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(90)
        }
        var startX = 0
        var startY = 0
        var downX = 0f
        var downY = 0f
        box.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    downX = event.rawX
                    downY = event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    val metrics = resources.displayMetrics
                    params.x = (startX + event.rawX - downX).toInt().coerceIn(0, (metrics.widthPixels - view.width).coerceAtLeast(0))
                    params.y = (startY + event.rawY - downY).toInt().coerceIn(0, (metrics.heightPixels - view.height).coerceAtLeast(0))
                    manager.updateViewLayout(view, params)
                }
            }
            true
        }
        manager.addView(box, params)
        window = box
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        window?.let { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it) }
        window = null
        super.onDestroy()
    }
}
