package com.lunar.externo

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.sqrt

class OverlayView(context: Context) : View(context) {
    companion object {
        @Volatile var players = listOf<PlayerData>()
        @Volatile var showESP = true
    }

    private val paint = Paint().apply {
        color = Color.GREEN; style = Paint.Style.STROKE; strokeWidth = 5f
    }
    private val textPaint = Paint().apply {
        color = Color.WHITE; textSize = 35f; typeface = Typeface.DEFAULT_BOLD
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!showESP || players.isEmpty()) {
            postInvalidateOnAnimation()
            return
        }

        val centerX = width / 2f
        val centerY = height / 2f

        for (p in players) {
            // Isso é uma simulação visual. Para o ESP real, a ViewMatrix precisa ser lida.
            // Como o C++ tá mandando dados, ele vai desenhar um quadrado no centro pra provar que funciona.
            val dist = sqrt(p.x.pow(2) + p.y.pow(2) + p.z.pow(2))
            if (dist > 300f) continue 

            val size = (200f - (dist * 0.5f)).coerceAtLeast(30f)
            val rect = RectF(centerX - size/2, centerY - size/2, centerX + size/2, centerY + size/2)
            
            canvas.drawRect(rect, paint)
            canvas.drawText("HP: ${p.health.toInt()}", rect.left, rect.top - 10, textPaint)
            canvas.drawText("TIME: ${p.team}", rect.left, rect.top - 50, textPaint)
        }
        postInvalidateOnAnimation()
    }
}
