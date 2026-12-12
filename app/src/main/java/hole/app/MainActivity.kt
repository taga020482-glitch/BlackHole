package hole.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                @Suppress("DEPRECATION")
                val maxMode = windowManager.defaultDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
                if (maxMode != null) {
                    window.attributes = window.attributes.apply { preferredDisplayModeId = maxMode.modeId }
                }
            } catch (e: Exception) {}
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(0xFF07050A.toInt())
        }

        val title = TextView(this).apply {
            text = "GARGANTUA // BLACK HOLE"
            textSize = 20f
            setTextColor(0xFFFFAA33.toInt())
            setPadding(0, 0, 0, 32)
        }

        val btnStart = Button(this).apply {
            text = "Открыть чёрную дыру на экране"
            textSize = 15f
            setOnClickListener { checkAndStart() }
        }

        val btnStop = Button(this).apply {
            text = "Закрыть сингулярность"
            textSize = 14f
            setOnClickListener { stopService(Intent(this@MainActivity, HoleService::class.java)) }
        }

        val btnTheme = Button(this).apply {
            text = "Спектр (Золото / Квазар / Багровый)"
            textSize = 13f
            setOnClickListener { HoleService.instance?.nextTheme() }
        }

        val btnSize = Button(this).apply {
            text = "Размер (Средний / Большой)"
            textSize = 13f
            setOnClickListener { HoleService.instance?.toggleSize() }
        }

        layout.addView(title)
        layout.addView(btnStart)
        layout.addView(btnStop)
        layout.addView(btnTheme)
        layout.addView(btnSize)
        setContentView(layout)
    }

    private fun checkAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Разреши показ поверх других окон!", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val i = Intent(this, HoleService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        moveTaskToBack(true)
    }
}
class HoleService : Service(), SensorEventListener {
    private lateinit var wm: WindowManager
    private lateinit var web: WebView
    private lateinit var touchSensor: View
    private lateinit var sensorManager: SensorManager

    companion object {
        var instance: HoleService? = null
    }

    fun nextTheme() {
        if (::web.isInitialized) web.evaluateJavascript("window.nextTheme && window.nextTheme()", null)
    }

    fun toggleSize() {
        if (::web.isInitialized) web.evaluateJavascript("window.toggleSize && window.toggleSize()", null)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_HOLE") {
            stopSelf()
            return START_NOT_STICKY
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER && ::web.isInitialized) {
            val tx = event.values[0]
            val ty = event.values[1]
            web.evaluateJavascript("window.setTilt && window.setTilt($tx, $ty)", null)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onCreate() {
        super.onCreate()
        instance = this
        val chId = "hole_ch"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(chId, "Gargantua 3D", NotificationManager.IMPORTANCE_LOW)
            )
        }

        val stopIntent = Intent(this, HoleService::class.java).apply { action = "STOP_HOLE" }
        val stopPending = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE)

        startForeground(
            6,
            NotificationCompat.Builder(this, chId)
                .setContentTitle("Gargantua 3D активна")
                .setContentText("Нажми, чтобы закрыть")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "СТОП", stopPending)
                .build()
        )

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val webParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            flag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    @Suppress("DEPRECATION")
                    val maxMode = wm.defaultDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
                    if (maxMode != null) preferredDisplayModeId = maxMode.modeId
                } catch (e: Exception) {}
            }
        }

        web = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            settings.javaScriptEnabled = true
            webViewClient = WebViewClient()
            loadUrl("file:///android_asset/index.html")
        }

        val sensorParams = WindowManager.LayoutParams(
            1, 1, flag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }

        touchSensor = View(this).apply {
            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_OUTSIDE) {
                    web.evaluateJavascript("window.onTap && window.onTap(${e.rawX}, ${e.rawY})", null)
                }
                false
            }
        }

        wm.addView(web, webParams)
        wm.addView(touchSensor, sensorParams)
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        if (::sensorManager.isInitialized) sensorManager.unregisterListener(this)
        if (::web.isInitialized) { wm.removeView(web); web.destroy() }
        if (::touchSensor.isInitialized) wm.removeView(touchSensor)
    }
}
