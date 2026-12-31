package com.cg.ludo.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

enum class IconType {
    BACK, PAUSE, RESTART, SETTINGS, INFO, PLAY, USERS, BOT, HUMAN, TROPHY, SUN, MOON, EYE, SOUND_ON, SOUND_OFF, VIEW_3D
}

class IconView(
    context: Context,
    private var iconType: IconType,
    private var tint: Int = AppTheme.textPrimary
) : View(context) {

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val s = minOf(w, h)
        if (s <= 0f) return
        val cx = w * 0.5f
        val cy = h * 0.5f
        val sw = (s * 0.095f).coerceAtLeast(2f)
        stroke.color = tint
        stroke.strokeWidth = sw
        fill.color = tint

        when (iconType) {
            IconType.BACK -> {
                path.reset()
                path.moveTo(cx + s * 0.14f, cy - s * 0.28f)
                path.lineTo(cx - s * 0.16f, cy)
                path.lineTo(cx + s * 0.14f, cy + s * 0.28f)
                canvas.drawPath(path, stroke)
                canvas.drawLine(cx - s * 0.12f, cy, cx + s * 0.28f, cy, stroke)
            }
            IconType.PAUSE -> {
                val bw = s * 0.14f
                val bh = s * 0.54f
                val g = s * 0.09f
                rect.set(cx - g - bw, cy - bh * 0.5f, cx - g, cy + bh * 0.5f)
                canvas.drawRoundRect(rect, bw * 0.3f, bw * 0.3f, fill)
                rect.set(cx + g, cy - bh * 0.5f, cx + g + bw, cy + bh * 0.5f)
                canvas.drawRoundRect(rect, bw * 0.3f, bw * 0.3f, fill)
            }
            IconType.RESTART -> {
                val r = s * 0.27f
                rect.set(cx - r, cy - r, cx + r, cy + r)
                canvas.drawArc(rect, -60f, 290f, false, stroke)
                val ax = cx + (r * cos(Math.toRadians(-60.0))).toFloat()
                val ay = cy + (r * sin(Math.toRadians(-60.0))).toFloat()
                path.reset()
                path.moveTo(ax - s * 0.02f, ay - s * 0.14f)
                path.lineTo(ax + s * 0.06f, ay + s * 0.02f)
                path.lineTo(ax - s * 0.13f, ay + s * 0.03f)
                path.close()
                canvas.drawPath(path, fill)
            }
            IconType.SETTINGS -> {
                canvas.drawCircle(cx, cy, s * 0.24f, stroke)
                canvas.drawCircle(cx, cy, s * 0.11f, stroke)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    canvas.drawLine(
                        cx + (cos(a) * s * 0.24f).toFloat(),
                        cy + (sin(a) * s * 0.24f).toFloat(),
                        cx + (cos(a) * s * 0.39f).toFloat(),
                        cy + (sin(a) * s * 0.39f).toFloat(),
                        stroke
                    )
                }
            }
            IconType.INFO -> {
                canvas.drawCircle(cx, cy, s * 0.36f, stroke)
                canvas.drawCircle(cx, cy - s * 0.14f, sw * 0.6f, fill)
                canvas.drawLine(cx, cy, cx, cy + s * 0.19f, stroke)
            }
            IconType.PLAY -> {
                path.reset()
                path.moveTo(cx - s * 0.20f, cy - s * 0.27f)
                path.lineTo(cx + s * 0.27f, cy)
                path.lineTo(cx - s * 0.20f, cy + s * 0.27f)
                path.close()
                canvas.drawPath(path, fill)
            }
            IconType.USERS -> {
                canvas.drawCircle(cx - s * 0.12f, cy - s * 0.13f, s * 0.12f, fill)
                rect.set(cx - s * 0.33f, cy + s * 0.05f, cx + s * 0.09f, cy + s * 0.38f)
                canvas.drawArc(rect, 180f, 180f, true, fill)
                canvas.drawCircle(cx + s * 0.18f, cy - s * 0.10f, s * 0.09f, fill)
                rect.set(cx + s * 0.03f, cy + s * 0.06f, cx + s * 0.35f, cy + s * 0.36f)
                canvas.drawArc(rect, 210f, 150f, true, fill)
            }
            IconType.HUMAN -> {
                canvas.drawCircle(cx, cy - s * 0.16f, s * 0.15f, fill)
                rect.set(cx - s * 0.28f, cy + s * 0.04f, cx + s * 0.28f, cy + s * 0.43f)
                canvas.drawArc(rect, 180f, 180f, true, fill)
            }
            IconType.BOT -> {
                canvas.drawLine(cx, cy - s * 0.22f, cx, cy - s * 0.36f, stroke)
                canvas.drawCircle(cx, cy - s * 0.38f, sw * 0.6f, fill)
                rect.set(cx - s * 0.30f, cy - s * 0.21f, cx + s * 0.30f, cy + s * 0.24f)
                canvas.drawRoundRect(rect, s * 0.10f, s * 0.10f, stroke)
                canvas.drawCircle(cx - s * 0.11f, cy - s * 0.02f, sw * 0.65f, fill)
                canvas.drawCircle(cx + s * 0.11f, cy - s * 0.02f, sw * 0.65f, fill)
                canvas.drawLine(cx - s * 0.12f, cy + s * 0.12f, cx + s * 0.12f, cy + s * 0.12f, stroke)
            }
            IconType.TROPHY -> {
                rect.set(cx - s * 0.22f, cy - s * 0.32f, cx + s * 0.22f, cy + s * 0.08f)
                canvas.drawArc(rect, 0f, 180f, true, fill)
                canvas.drawRect(cx - s * 0.22f, cy - s * 0.32f, cx + s * 0.22f, cy - s * 0.12f, fill)
                rect.set(cx - s * 0.35f, cy - s * 0.25f, cx - s * 0.16f, cy - s * 0.02f)
                canvas.drawArc(rect, 90f, 180f, false, stroke)
                rect.set(cx + s * 0.16f, cy - s * 0.25f, cx + s * 0.35f, cy - s * 0.02f)
                canvas.drawArc(rect, -90f, 180f, false, stroke)
                canvas.drawRect(cx - s * 0.06f, cy + s * 0.06f, cx + s * 0.06f, cy + s * 0.24f, fill)
                rect.set(cx - s * 0.20f, cy + s * 0.22f, cx + s * 0.20f, cy + s * 0.32f)
                canvas.drawRoundRect(rect, s * 0.04f, s * 0.04f, fill)
            }
            IconType.SUN -> {
                canvas.drawCircle(cx, cy, s * 0.17f, fill)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    canvas.drawLine(
                        cx + (cos(a) * s * 0.26f).toFloat(),
                        cy + (sin(a) * s * 0.26f).toFloat(),
                        cx + (cos(a) * s * 0.37f).toFloat(),
                        cy + (sin(a) * s * 0.37f).toFloat(),
                        stroke
                    )
                }
            }
            IconType.MOON -> {
                path.reset()
                path.moveTo(cx + s * 0.14f, cy - s * 0.30f)
                path.cubicTo(cx - s * 0.18f, cy - s * 0.30f, cx - s * 0.32f, cy - s * 0.08f, cx - s * 0.30f, cy + s * 0.08f)
                path.cubicTo(cx - s * 0.27f, cy + s * 0.28f, cx - s * 0.06f, cy + s * 0.36f, cx + s * 0.15f, cy + s * 0.29f)
                path.cubicTo(cx + s * 0.25f, cy + s * 0.26f, cx + s * 0.33f, cy + s * 0.17f, cx + s * 0.34f, cy + s * 0.09f)
                path.cubicTo(cx + s * 0.18f, cy + s * 0.17f, cx - s * 0.04f, cy + s * 0.08f, cx - s * 0.05f, cy - s * 0.09f)
                path.cubicTo(cx - s * 0.06f, cy - s * 0.21f, cx + s * 0.03f, cy - s * 0.29f, cx + s * 0.14f, cy - s * 0.30f)
                path.close()
                canvas.drawPath(path, fill)
            }
            IconType.EYE -> {
                path.reset()
                path.moveTo(cx - s * 0.38f, cy)
                path.quadTo(cx, cy - s * 0.34f, cx + s * 0.38f, cy)
                path.quadTo(cx, cy + s * 0.34f, cx - s * 0.38f, cy)
                path.close()
                canvas.drawPath(path, stroke)
                canvas.drawCircle(cx, cy, s * 0.12f, fill)
            }
            IconType.SOUND_ON -> {
                path.reset()
                path.moveTo(cx - s * 0.34f, cy - s * 0.12f)
                path.lineTo(cx - s * 0.16f, cy - s * 0.12f)
                path.lineTo(cx + s * 0.04f, cy - s * 0.28f)
                path.lineTo(cx + s * 0.04f, cy + s * 0.28f)
                path.lineTo(cx - s * 0.16f, cy + s * 0.12f)
                path.lineTo(cx - s * 0.34f, cy + s * 0.12f)
                path.close()
                canvas.drawPath(path, fill)
                rect.set(cx - s * 0.02f, cy - s * 0.16f, cx + s * 0.20f, cy + s * 0.16f)
                canvas.drawArc(rect, -52f, 104f, false, stroke)
                rect.set(cx - s * 0.06f, cy - s * 0.28f, cx + s * 0.34f, cy + s * 0.28f)
                canvas.drawArc(rect, -52f, 104f, false, stroke)
            }
            IconType.SOUND_OFF -> {
                path.reset()
                path.moveTo(cx - s * 0.34f, cy - s * 0.12f)
                path.lineTo(cx - s * 0.16f, cy - s * 0.12f)
                path.lineTo(cx + s * 0.04f, cy - s * 0.28f)
                path.lineTo(cx + s * 0.04f, cy + s * 0.28f)
                path.lineTo(cx - s * 0.16f, cy + s * 0.12f)
                path.lineTo(cx - s * 0.34f, cy + s * 0.12f)
                path.close()
                canvas.drawPath(path, fill)
                canvas.drawLine(cx + s * 0.15f, cy - s * 0.13f, cx + s * 0.35f, cy + s * 0.13f, stroke)
                canvas.drawLine(cx + s * 0.35f, cy - s * 0.13f, cx + s * 0.15f, cy + s * 0.13f, stroke)
            }
            IconType.VIEW_3D -> {
                val r = s * 0.32f
                val h = r * 0.50f
                // Isometric hexagon cube outline + inner Y spokes
                path.reset()
                path.moveTo(cx, cy - r)
                path.lineTo(cx + r * 0.866f, cy - h)
                path.lineTo(cx + r * 0.866f, cy + h)
                path.lineTo(cx, cy + r)
                path.lineTo(cx - r * 0.866f, cy + h)
                path.lineTo(cx - r * 0.866f, cy - h)
                path.close()
                canvas.drawPath(path, stroke)
                canvas.drawLine(cx, cy, cx, cy + r, stroke)
                canvas.drawLine(cx, cy, cx + r * 0.866f, cy - h, stroke)
                canvas.drawLine(cx, cy, cx - r * 0.866f, cy - h, stroke)
            }
        }
    }
}
