package com.lunar.externo

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import java.io.File
import java.io.FileInputStream
import kotlin.concurrent.thread

data class PlayerData(val x: Float, val y: Float, val z: Float, val team: Int, val health: Float)

class ModMenuService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var menuView: LinearLayout
    private var isRunning = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(1, createNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        buildPanel()
        startPipeReader()
    }

    private fun buildPanel() {
        menuView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xE6000000.toInt())
            setPadding(30, 30, 30, 30)
        }

        val title = TextView(this).apply {
            text = "LUNAR EXTERNO"
            setTextColor(0xFFFF6B00.toInt())
            textSize = 18f
        }

        val espSwitch = Switch(this).apply {
            text = "ESP (Caixas)"
            setTextColor(0xFFFF6B00.toInt())
            setOnCheckedChangeListener { _, isChecked -> OverlayView.showESP = isChecked }
        }

        val aimSwitch = Switch(this).apply {
            text = "Aim Assist (Acessibilidade)"
            setTextColor(0xFFFF6B00.toInt())
            setOnCheckedChangeListener { _, isChecked -> AimService.isAimEnabled = isChecked }
        }

        menuView.addView(title)
        menuView.addView(espSwitch)
        menuView.addView(aimSwitch)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100; y = 200
        }
        windowManager.addView(menuView, params)
        
        val espView = OverlayView(this)
        windowManager.addView(espView, WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ))
    }

    private fun startPipeReader() {
        thread {
            val fifo = File("/data/local/tmp/lunar_esp")
            while (isRunning) {
                if (fifo.exists()) {
                    try {
                        val reader = FileInputStream(fifo).bufferedReader()
                        var line = reader.readLine()
                        val list = mutableListOf<PlayerData>()
                        while (line != null) {
                            val p = line.split(",")
                            if (p.size == 5) list.add(PlayerData(p[0].toFloat(), p[1].toFloat(), p[2].toFloat(), p[3].toInt(), p[4].toFloat()))
                            if (list.size > 50) break
                            line = reader.readLine()
                        }
                        OverlayView.players = list
                        reader.close()
                    } catch (e: Exception) { }
                }
                Thread.sleep(16)
            }
        }
    }

    private fun createNotification(): Notification {
        val channelId = "lunar_service"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Lunar", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        return Notification.Builder(this, channelId).setContentTitle("Lunar Externo").setContentText("Ativo").setSmallIcon(android.R.drawable.ic_menu_compass).build()
    }

    override fun onDestroy() {
        isRunning = false
        if (::menuView.isInitialized) windowManager.removeView(menuView)
        super.onDestroy()
    }
}
