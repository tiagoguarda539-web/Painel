package com.lunar.externo

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class AimService : AccessibilityService() {
    companion object { @Volatile var isAimEnabled = false }
    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() { handler.post(aimLoop) }

    private val aimLoop = object : Runnable {
        override fun run() {
            if (isAimEnabled && OverlayView.players.isNotEmpty()) {
                val cx = resources.displayMetrics.widthPixels / 2f
                val cy = resources.displayMetrics.heightPixels / 2f

                // Movimento simulado. Para travar de verdade, usaria o WorldToScreen do ViewMatrix.
                val path = Path().apply {
                    moveTo(cx, cy)
                    lineTo(cx, cy - 40f)
                }
                val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 30L)).build()
                dispatchGesture(g, null, null)
            }
            handler.postDelayed(this, 50L)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
