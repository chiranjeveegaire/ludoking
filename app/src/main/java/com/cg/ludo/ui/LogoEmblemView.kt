package com.cg.ludo.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import com.cg.ludo.engine.PlayerColor

/**
 * Crisp geometric 4-color mini studio Ludo board + tilted crimson-red die emblem.
 */
class LogoEmblemView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = minOf(width, height).toFloat()
        if (s <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        val card = s * 0.88f
        val half = card / 2f
        val r = card * 0.24f

        // Drop shadow
        rect.set(cx - half, cy - half + s * 0.04f, cx + half, cy + half + s * 0.04f)
        paint.shader = null
        paint.color = 0x55000000
        canvas.drawRoundRect(rect, r, r, paint)

        // Outer studio charcoal slab (#2F2F2F)
        rect.set(cx - half, cy - half, cx + half, cy + half)
        paint.shader = LinearGradient(
            cx - half, cy - half, cx + half, cy + half,
            0xFF3A3A3D.toInt(), 0xFF222225.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, r, r, paint)
        paint.shader = null
        stroke.color = 0x44FFFFFF
        stroke.strokeWidth = s * 0.025f
        canvas.drawRoundRect(rect, r, r, stroke)

        // 4 corner tokens
        val off = card * 0.27f
        val tr = card * 0.145f
        drawDisc(canvas, cx - off, cy - off, tr, AppTheme.primary(PlayerColor.RED), AppTheme.dark(PlayerColor.RED))
        drawDisc(canvas, cx + off, cy - off, tr, AppTheme.primary(PlayerColor.GREEN), AppTheme.dark(PlayerColor.GREEN))
        drawDisc(canvas, cx - off, cy + off, tr, AppTheme.primary(PlayerColor.BLUE), AppTheme.dark(PlayerColor.BLUE))
        drawDisc(canvas, cx + off, cy + off, tr, AppTheme.primary(PlayerColor.YELLOW), AppTheme.dark(PlayerColor.YELLOW))

        // Center tilted crimson-red die (inspired by ludo3-nextJS dice_highres_red.glb)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-12f)
        val ds = card * 0.37f
        val dh = ds / 2f
        rect.set(-dh, -dh + ds * 0.08f, dh, dh + ds * 0.08f)
        paint.color = 0x66000000
        canvas.drawRoundRect(rect, ds * 0.22f, ds * 0.22f, paint)
        rect.set(-dh, -dh, dh, dh)
        paint.shader = LinearGradient(-dh, -dh, dh, dh, AppTheme.diceTop, AppTheme.diceBottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, ds * 0.22f, ds * 0.22f, paint)
        paint.shader = null
        stroke.color = 0x88FFFFFF.toInt()
        stroke.strokeWidth = ds * 0.04f
        canvas.drawRoundRect(rect, ds * 0.22f, ds * 0.22f, stroke)
        paint.color = Color.WHITE
        val pr = ds * 0.095f
        val pd = ds * 0.24f
        canvas.drawCircle(-pd, -pd, pr, paint)
        canvas.drawCircle(pd, -pd, pr, paint)
        canvas.drawCircle(0f, 0f, pr, paint)
        canvas.drawCircle(-pd, pd, pr, paint)
        canvas.drawCircle(pd, pd, pr, paint)
        canvas.restore()
    }

    private fun drawDisc(canvas: Canvas, x: Float, y: Float, r: Float, c1: Int, c2: Int) {
        if (r <= 0f) return
        paint.color = 0x44000000
        canvas.drawCircle(x, y + r * 0.14f, r, paint)
        paint.shader = LinearGradient(x - r, y - r, x + r, y + r, c1, c2, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, r, paint)
        paint.shader = null
        stroke.color = 0xCCFFFFFF.toInt()
        stroke.strokeWidth = r * 0.16f
        canvas.drawCircle(x, y, r * 0.92f, stroke)
        paint.color = 0x66FFFFFF
        canvas.drawCircle(x - r * 0.26f, y - r * 0.28f, r * 0.24f, paint)
    }
}
