package com.cg.ludo.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import com.cg.ludo.engine.AppThemeMode
import com.cg.ludo.engine.PlayerColor

/**
 * Clean 3D-studio grid & atmospheric gradient backdrop inspired by ludo3-nextJS.
 */
class HomeBackdropView(context: Context) : View(context) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastW = 0
    private var lastH = 0
    private var lastMode: AppThemeMode? = null

    fun refreshTheme() {
        lastMode = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (width != lastW || height != lastH || lastMode != AppTheme.mode) {
            lastW = width
            lastH = height
            lastMode = AppTheme.mode
            bgPaint.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(AppTheme.bgTop, AppTheme.bgMid, AppTheme.bgBottom),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Subtle architectural studio grid lines echoing ludo3-nextJS's 3D gridHelper floor
        val step = AppTheme.dpF(context, 32f).coerceAtLeast(24f)
        gridPaint.color = AppTheme.backdropGridLine
        gridPaint.strokeWidth = 1f
        var x = (w * 0.5f) % step
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, gridPaint)
            x += step
        }
        var y = (h * 0.5f) % step
        while (y < h) {
            canvas.drawLine(0f, y, w, y, gridPaint)
            y += step
        }

        val a = AppTheme.orbAlpha
        drawOrb(canvas, w * 0.14f, h * 0.14f, minOf(w, h) * 0.52f, AppTheme.withAlpha(AppTheme.primary(PlayerColor.RED), a))
        drawOrb(canvas, w * 0.88f, h * 0.20f, minOf(w, h) * 0.48f, AppTheme.withAlpha(AppTheme.primary(PlayerColor.GREEN), a))
        drawOrb(canvas, w * 0.16f, h * 0.86f, minOf(w, h) * 0.50f, AppTheme.withAlpha(AppTheme.primary(PlayerColor.BLUE), a))
        drawOrb(canvas, w * 0.86f, h * 0.82f, minOf(w, h) * 0.46f, AppTheme.withAlpha(AppTheme.primary(PlayerColor.YELLOW), a))
    }

    private fun drawOrb(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        if (radius <= 0f) return
        orbPaint.shader = RadialGradient(cx, cy, radius, color, 0x00000000, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius, orbPaint)
    }
}
