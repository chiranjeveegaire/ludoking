package com.cg.ludo.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * True real-time 3D cube die rendered with pure Kotlin Canvas math (zero external dependencies).
 * Features 6 opposite-sum-to-7 faces, perspective projection, back-face culling, directional
 * face shading, seamless solid edges, free-floating drag/flick physics, and full 360° 3D tumble.
 */
class DiceView(context: Context) : View(context) {

    var onRollTap: (() -> Unit)? = null

    private var displayValue = 1
    private var accentColor = 0xFF2563EB.toInt()
    private var canRoll = false
    private var isRolling = false
    private var hapticsEnabled = true

    // Gesture & physics state
    private var velocityTracker: VelocityTracker? = null
    private var downRawX = 0f
    private var downRawY = 0f
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f
    private var isDragging = false
    private var didMoveBeyondSlop = false
    private var hasCustomPosition = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    // 3D pose (degrees). Rest pose places displayValue flat & upright facing +Z (viewer).
    private var rotXDeg = 0f
    private var rotYDeg = 0f
    private var rotZDeg = 0f
    private var liftScale = 1f
    private var shadowDrop = 0f
    private var pulsePhase = 0f

    private var pulseAnimator: ValueAnimator? = null
    private var rollAnimator: ValueAnimator? = null

    // Cached physics throw velocity passed from ACTION_UP into animateRollTo
    private var pendingVx = 0f
    private var pendingVy = 0f

    // Reusable drawing primitives (zero per-frame allocations in onDraw)
    private val podFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val podStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pipRimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pipHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF }
    private val rect = RectF()
    private val quadPath = Path()
    private val faceMatrix = Matrix()

    // Reusable 3D cube buffers (8 vertices, 6 faces)
    private val projX = FloatArray(8)
    private val projY = FloatArray(8)
    private val rotVx = FloatArray(8)
    private val rotVy = FloatArray(8)
    private val rotVz = FloatArray(8)
    private val srcQuad = FloatArray(8)
    private val dstQuad = FloatArray(8)
    private val faceDepth = FloatArray(6)
    private val faceLight = FloatArray(6)
    private val drawOrder = IntArray(6)

    // Standard right-hand die: opposite faces always sum to 7 (1-6, 2-5, 3-4)
    private class FaceDef(
        val value: Int,
        val v0: Int, val v1: Int, val v2: Int, val v3: Int, // TL, TR, BR, BL in viewer space when facing +Z
        val nx: Float, val ny: Float, val nz: Float
    )

    // Cube corners: X right, Y down, Z toward viewer
    // 0:(-,-,+), 1:(+,-,+), 2:(+,+,+), 3:(-,+,+)
    // 4:(-,-,-), 5:(+,-,-), 6:(+,+,-), 7:(-,+,-)
    private val baseVx = floatArrayOf(-0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f)
    private val baseVy = floatArrayOf(-0.5f, -0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f)
    private val baseVz = floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f, -0.5f, -0.5f, -0.5f, -0.5f)

    private val faces = arrayOf(
        FaceDef(1, 0, 1, 2, 3, 0f, 0f, 1f),   // Front (+Z)
        FaceDef(6, 5, 4, 7, 6, 0f, 0f, -1f),  // Back (-Z)
        FaceDef(2, 1, 5, 6, 2, 1f, 0f, 0f),   // Right (+X)
        FaceDef(5, 4, 0, 3, 7, -1f, 0f, 0f),  // Left (-X)
        FaceDef(3, 4, 5, 1, 0, 0f, -1f, 0f),  // Top (-Y)
        FaceDef(4, 3, 2, 6, 7, 0f, 1f, 0f)    // Bottom (+Y)
    )

    init {
        isClickable = true
        isFocusable = true
        elevation = AppTheme.dpF(context, 12f)
        contentDescription = "3D draggable dice — tap or flick to roll"
        applyRestPose(displayValue)
    }

    private fun restPoseFor(value: Int): Pair<Float, Float> = when (value) {
        1 -> 0f to 0f
        6 -> 0f to 180f
        2 -> 0f to -90f
        5 -> 0f to 90f
        3 -> -90f to 0f
        4 -> 90f to 0f
        else -> 0f to 0f
    }

    private fun applyRestPose(value: Int) {
        val (rx, ry) = restPoseFor(value)
        rotXDeg = rx
        rotYDeg = ry
        rotZDeg = 0f
    }

    private fun spinTarget(start: Float, rest: Float, dir: Float, fullTurns: Int): Float {
        val diff = ((rest - start) % 360f + 540f) % 360f - 180f // [-180, 180)
        val aligned = when {
            dir > 0f && diff < 0f -> diff + 360f
            dir < 0f && diff > 0f -> diff - 360f
            else -> diff
        }
        return start + aligned + dir * fullTurns * 360f
    }

    fun updateState(value: Int, color: Int, enabled: Boolean, haptics: Boolean) {
        val clamped = value.coerceIn(1, 6)
        if (!isRolling) {
            displayValue = clamped
            if (!isDragging) applyRestPose(clamped)
        }
        accentColor = color
        canRoll = enabled && !isRolling
        hapticsEnabled = haptics
        contentDescription = if (canRoll) {
            "3D dice showing $displayValue. Tap or drag and flick to roll."
        } else {
            "3D dice showing $displayValue. Drag to move anywhere."
        }
        updatePulse()
        invalidate()
    }

    val isDocked: Boolean get() = !hasCustomPosition

    fun dockTo(targetX: Float, targetY: Float, animate: Boolean) {
        if (hasCustomPosition || isDragging || isRolling) return
        val p = parent as? ViewGroup ?: return
        if (p.width <= 0 || p.height <= 0 || width <= 0 || height <= 0) return
        val maxX = (p.width - width).coerceAtLeast(0).toFloat()
        val maxY = (p.height - height).coerceAtLeast(0).toFloat()
        val pad = AppTheme.dpF(context, 2f).coerceAtMost(minOf(maxX, maxY) * 0.5f)
        val clampedX = targetX.coerceIn(pad, (maxX - pad).coerceAtLeast(pad))
        val clampedY = targetY.coerceIn(pad, (maxY - pad).coerceAtLeast(pad))
        if (hypot((x - clampedX).toDouble(), (y - clampedY).toDouble()) < 2.0) {
            x = clampedX
            y = clampedY
            return
        }
        animate().cancel()
        if (animate) {
            animate().x(clampedX).y(clampedY).setDuration(220L).start()
        } else {
            x = clampedX
            y = clampedY
        }
    }

    fun placeDefaultPosition(parentW: Int, parentH: Int, preferRightSide: Boolean) {
        if (parentW <= 0 || parentH <= 0 || width <= 0 || height <= 0) return
        if (!hasCustomPosition) {
            val margin = AppTheme.dpF(context, 14f)
            x = (parentW - width - margin).coerceAtLeast(margin)
            y = (parentH - height - AppTheme.dpF(context, 14f)).coerceAtLeast(margin)
        }
        clampToParent()
    }

    fun resetCustomPosition() {
        hasCustomPosition = false
    }

    fun clampToParent() {
        val p = parent as? ViewGroup ?: return
        if (p.width <= 0 || p.height <= 0 || width <= 0 || height <= 0) return
        val maxX = (p.width - width).coerceAtLeast(0).toFloat()
        val maxY = (p.height - height).coerceAtLeast(0).toFloat()
        val pad = AppTheme.dpF(context, 4f).coerceAtMost(minOf(maxX, maxY) * 0.5f)
        x = x.coerceIn(pad, (maxX - pad).coerceAtLeast(pad))
        y = y.coerceIn(pad, (maxY - pad).coerceAtLeast(pad))
    }

    /**
     * Rolls the real 3D cube with full multi-axis 360° rotation, bouncing off screen edges when
     * flicked, and landing seamlessly upright on [finalValue] with zero end snap.
     */
    fun animateRollTo(finalValue: Int, fast: Boolean, onComplete: () -> Unit) {
        rollAnimator?.cancel()
        val targetVal = finalValue.coerceIn(1, 6)
        isRolling = true
        canRoll = false
        updatePulse()

        val p = parent as? ViewGroup
        val parentW = p?.width ?: 0
        val parentH = p?.height ?: 0
        val pad = AppTheme.dpF(context, 6f)

        var vx = pendingVx
        var vy = pendingVy
        pendingVx = 0f
        pendingVy = 0f

        val hasThrow = hypot(vx.toDouble(), vy.toDouble()) > AppTheme.dpF(context, 160f)
        val dirY = when {
            vx < -20f -> -1f
            vx > 20f -> 1f
            Random.nextBoolean() -> 1f
            else -> -1f
        }
        val dirX = when {
            vy > 20f -> -1f
            vy < -20f -> 1f
            Random.nextBoolean() -> 1f
            else -> -1f
        }
        val dirZ = if (dirY > 0f) 1f else -1f

        val turnsMain = if (hasThrow) 2 else 1
        val turnsCross = 1

        val startX = rotXDeg
        val startY = rotYDeg
        val startZ = rotZDeg

        val (restX, restY) = restPoseFor(targetVal)
        val targetX = spinTarget(startX, restX, dirX, turnsCross)
        val targetY = spinTarget(startY, restY, dirY, turnsMain)
        val targetZ = spinTarget(startZ, 0f, dirZ, turnsCross)

        val totalMs = if (fast) (if (hasThrow) 480L else 420L) else if (hasThrow) 820L else 700L
        var lastNs = System.nanoTime()

        rollAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = totalMs
            interpolator = DecelerateInterpolator(1.55f)
            addUpdateListener { va ->
                val progress = va.animatedValue as Float

                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.005f, 0.04f)
                lastNs = now

                if (hasThrow && parentW > width && parentH > height) {
                    val maxX = parentW - width - pad
                    val maxY = parentH - height - pad
                    var nx = x + vx * dt
                    var ny = y + vy * dt
                    var bounced = false
                    if (nx < pad) {
                        nx = pad
                        vx = abs(vx) * 0.68f
                        bounced = true
                    } else if (nx > maxX) {
                        nx = maxX
                        vx = -abs(vx) * 0.68f
                        bounced = true
                    }
                    if (ny < pad) {
                        ny = pad
                        vy = abs(vy) * 0.68f
                        bounced = true
                    } else if (ny > maxY) {
                        ny = maxY
                        vy = -abs(vy) * 0.68f
                        bounced = true
                    }
                    x = nx
                    y = ny
                    val damping = if (fast) 0.89f else 0.94f
                    vx *= damping
                    vy *= damping
                    if (bounced && hapticsEnabled && isAttachedToWindow) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                }

                val arc = sin(progress * Math.PI).toFloat()
                liftScale = 1f + arc * 0.18f
                shadowDrop = arc * 0.95f
                rotXDeg = startX + (targetX - startX) * progress
                rotYDeg = startY + (targetY - startY) * progress
                rotZDeg = startZ + (targetZ - startZ) * progress
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: Animator) {
                    isRolling = false
                    displayValue = targetVal
                    liftScale = 1f
                    shadowDrop = 0f
                    applyRestPose(targetVal)
                    if (isAttachedToWindow) clampToParent()
                    invalidate()
                    if (!cancelled) onComplete()
                }
            })
            start()
        }
    }

    private fun updatePulse() {
        if (canRoll && isAttachedToWindow) {
            if (pulseAnimator == null) {
                pulseAnimator = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
                    duration = 1400L
                    repeatCount = ValueAnimator.INFINITE
                    addUpdateListener {
                        pulsePhase = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
        } else {
            pulseAnimator?.cancel()
            pulseAnimator = null
            pulsePhase = 0f
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updatePulse()
    }

    override fun onDetachedFromWindow() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        rollAnimator?.cancel()
        rollAnimator = null
        releaseVelocityTracker()
        super.onDetachedFromWindow()
    }

    private fun releaseVelocityTracker() {
        runCatching { velocityTracker?.recycle() }
        velocityTracker = null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (isRolling) return true
                parent?.requestDisallowInterceptTouchEvent(true)
                downRawX = event.rawX
                downRawY = event.rawY
                dragOffsetX = x - downRawX
                dragOffsetY = y - downRawY
                isDragging = true
                didMoveBeyondSlop = false
                releaseVelocityTracker()
                velocityTracker = runCatching { VelocityTracker.obtain().apply { addMovement(event) } }.getOrNull()

                // Pop slightly into 3D perspective when grabbed
                val (restX, restY) = restPoseFor(displayValue)
                rotXDeg = restX + 14f
                rotYDeg = restY - 14f
                liftScale = 1.12f
                shadowDrop = 0.7f
                if (hapticsEnabled && isAttachedToWindow) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isDragging) return true
                velocityTracker?.addMovement(event)
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!didMoveBeyondSlop && hypot(dx.toDouble(), dy.toDouble()) > touchSlop) {
                    didMoveBeyondSlop = true
                    hasCustomPosition = true
                }
                if (didMoveBeyondSlop) {
                    x = event.rawX + dragOffsetX
                    y = event.rawY + dragOffsetY
                    clampToParent()
                    velocityTracker?.computeCurrentVelocity(1000)
                    val vx = velocityTracker?.xVelocity ?: 0f
                    val vy = velocityTracker?.yVelocity ?: 0f
                    val (restX, restY) = restPoseFor(displayValue)
                    // Smooth tactile 3D tilt showing side faces as you carry/swing the die in hand
                    rotYDeg = restY + (vx / 48f).coerceIn(-42f, 42f)
                    rotXDeg = restX - (vy / 48f).coerceIn(-42f, 42f)
                    rotZDeg = (vx / 140f).coerceIn(-16f, 16f)
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!isDragging) return true
                isDragging = false
                velocityTracker?.addMovement(event)
                velocityTracker?.computeCurrentVelocity(1000, AppTheme.dpF(context, 1400f))
                val vx = velocityTracker?.xVelocity ?: 0f
                val vy = velocityTracker?.yVelocity ?: 0f
                val speed = hypot(vx.toDouble(), vy.toDouble()).toFloat()
                releaseVelocityTracker()

                liftScale = 1f
                shadowDrop = 0f

                val flickThreshold = AppTheme.dpF(context, 280f)
                val isTap = !didMoveBeyondSlop
                val isFlick = didMoveBeyondSlop && speed >= flickThreshold

                if (canRoll && (isTap || isFlick)) {
                    if (isFlick) {
                        pendingVx = vx.coerceIn(-AppTheme.dpF(context, 920f), AppTheme.dpF(context, 920f))
                        pendingVy = vy.coerceIn(-AppTheme.dpF(context, 920f), AppTheme.dpF(context, 920f))
                    }
                    performClick()
                    onRollTap?.invoke()
                } else {
                    applyRestPose(displayValue)
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                releaseVelocityTracker()
                liftScale = 1f
                shadowDrop = 0f
                applyRestPose(displayValue)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val minDim = minOf(w, h)
        if (minDim <= 0f) return

        val cx = w * 0.5f
        val cy = h * 0.5f
        val dieSize = minDim * 0.56f * liftScale
        val half = dieSize * 0.5f
        val corner = dieSize * 0.22f

        // Player-colored glowing pod halo when it is the human's turn to roll
        if (canRoll && !isDragging) {
            val wave = (sin(pulsePhase.toDouble()).toFloat() + 1f) * 0.5f
            val hSize = minDim * 0.37f
            val pad = minDim * (0.045f + wave * 0.03f)
            rect.set(cx - hSize - pad, cy - hSize - pad, cx + hSize + pad, cy + hSize + pad)
            val podR = corner + pad * 0.55f
            podFillPaint.color = AppTheme.withAlpha(accentColor, (44 + wave * 42).toInt())
            canvas.drawRoundRect(rect, podR, podR, podFillPaint)
            podStrokePaint.color = AppTheme.withAlpha(accentColor, (150 + wave * 100).toInt())
            podStrokePaint.strokeWidth = maxOf(2f, minDim * 0.038f)
            canvas.drawRoundRect(rect, podR, podR, podStrokePaint)

            val outerPad = pad + minDim * (0.025f + wave * 0.035f)
            rect.set(cx - hSize - outerPad, cy - hSize - outerPad, cx + hSize + outerPad, cy + hSize + outerPad)
            glowPaint.color = AppTheme.withAlpha(0xFFFFFFFF.toInt(), (110 + (1f - wave) * 90).toInt())
            glowPaint.strokeWidth = maxOf(1.2f, minDim * 0.02f)
            canvas.drawRoundRect(rect, corner + outerPad * 0.55f, corner + outerPad * 0.55f, glowPaint)
        }

        // Ground cast shadow reacting to bounce height
        val baseHalf = minDim * 0.56f * 0.5f
        val sOffY = baseHalf * (0.20f + shadowDrop * 0.34f)
        val sPad = shadowDrop * baseHalf * 0.16f
        rect.set(cx - baseHalf - sPad, cy - baseHalf + sOffY, cx + baseHalf + sPad, cy + baseHalf + sOffY + sPad * 0.35f)
        shadowPaint.color = AppTheme.withAlpha(0xFF000000.toInt(), (104 - (shadowDrop * 26f).toInt()).coerceIn(40, 112))
        canvas.drawRoundRect(rect, corner + sPad, corner + sPad, shadowPaint)

        // Build 3D rotation matrix: R = Rz * Ry * Rx
        val rx = Math.toRadians(rotXDeg.toDouble())
        val ry = Math.toRadians(rotYDeg.toDouble())
        val rz = Math.toRadians(rotZDeg.toDouble())
        val cxR = cos(rx).toFloat(); val sxR = sin(rx).toFloat()
        val cyR = cos(ry).toFloat(); val syR = sin(ry).toFloat()
        val czR = cos(rz).toFloat(); val szR = sin(rz).toFloat()

        val liftY = cy - shadowDrop * baseHalf * 0.22f
        val focal = 3.6f

        // Rotate and perspective-project all 8 cube vertices
        for (i in 0 until 8) {
            val x0 = baseVx[i]
            val y0 = baseVy[i]
            val z0 = baseVz[i]

            // Rotate X
            val y1 = y0 * cxR - z0 * sxR
            val z1 = y0 * sxR + z0 * cxR
            // Rotate Y
            val x2 = x0 * cyR + z1 * syR
            val z2 = -x0 * syR + z1 * cyR
            // Rotate Z
            val x3 = x2 * czR - y1 * szR
            val y3 = x2 * szR + y1 * czR

            rotVx[i] = x3
            rotVy[i] = y3
            rotVz[i] = z2

            val denom = (focal - z2).coerceAtLeast(1.2f)
            val pScale = focal / denom
            projX[i] = cx + x3 * dieSize * pScale
            projY[i] = liftY + y3 * dieSize * pScale
        }

        // Studio directional light vector (top-left in front of viewer)
        val lx = -0.35f; val ly = -0.52f; val lz = 0.78f

        var visibleCount = 0
        for (fi in 0 until 6) {
            val f = faces[fi]
            // Screen-space signed area back-face culling (CW in Y-down screen space has positive cross)
            val ax = projX[f.v1] - projX[f.v0]
            val ay = projY[f.v1] - projY[f.v0]
            val bx = projX[f.v3] - projX[f.v0]
            val by = projY[f.v3] - projY[f.v0]
            if (ax * by - ay * bx <= 2f) continue

            // Rotate outward normal using exact same Rz * Ry * Rx
            val ny1 = f.ny * cxR - f.nz * sxR
            val nz1 = f.ny * sxR + f.nz * cxR
            val nx2 = f.nx * cyR + nz1 * syR
            val nz2 = -f.nx * syR + nz1 * cyR
            val nx3 = nx2 * czR - ny1 * szR
            val ny3 = nx2 * szR + ny1 * czR

            val dot = (nx3 * lx + ny3 * ly + nz2 * lz).coerceIn(-0.4f, 1f)
            faceLight[fi] = (dot + 0.35f) / 1.35f
            faceDepth[fi] = (rotVz[f.v0] + rotVz[f.v1] + rotVz[f.v2] + rotVz[f.v3]) * 0.25f
            drawOrder[visibleCount++] = fi
        }

        // Insertion sort visible faces (at most 3!) back-to-front
        for (i in 1 until visibleCount) {
            val key = drawOrder[i]
            val keyDepth = faceDepth[key]
            var j = i - 1
            while (j >= 0 && faceDepth[drawOrder[j]] > keyDepth) {
                drawOrder[j + 1] = drawOrder[j]
                j--
            }
            drawOrder[j + 1] = key
        }

        // Local square coordinates mapped onto each 3D projected face via setPolyToPoly
        srcQuad[0] = -half; srcQuad[1] = -half
        srcQuad[2] = half;  srcQuad[3] = -half
        srcQuad[4] = half;  srcQuad[5] = half
        srcQuad[6] = -half; srcQuad[7] = half

        val edgeBaseCol = AppTheme.diceEdge
        val edgeRimDark = AppTheme.diceEdgeDark
        val brightTop = AppTheme.diceTop
        val shadedBot = AppTheme.diceBottom

        for (k in 0 until visibleCount) {
            val fi = drawOrder[k]
            val f = faces[fi]
            val shade = faceLight[fi].coerceIn(0f, 1f)

            val x0 = projX[f.v0]; val y0 = projY[f.v0]
            val x1 = projX[f.v1]; val y1 = projY[f.v1]
            val x2 = projX[f.v2]; val y2 = projY[f.v2]
            val x3 = projX[f.v3]; val y3 = projY[f.v3]

            // 1. Solid outer cube shell quad with deep ruby molded rim (zero gaps during 360 rotation)
            quadPath.reset()
            quadPath.moveTo(x0, y0)
            quadPath.lineTo(x1, y1)
            quadPath.lineTo(x2, y2)
            quadPath.lineTo(x3, y3)
            quadPath.close()
            val edgeCol = lerpColor(edgeBaseCol, brightTop, shade * 0.42f)
            edgePaint.color = edgeCol
            canvas.drawPath(quadPath, edgePaint)
            edgeStrokePaint.color = AppTheme.withAlpha(edgeRimDark, 210)
            edgeStrokePaint.strokeWidth = maxOf(1.4f, dieSize * 0.032f)
            canvas.drawPath(quadPath, edgeStrokePaint)

            // 2. Perspective-warped glossy crimson-red molded face & crisp white dimpled pips
            dstQuad[0] = x0; dstQuad[1] = y0
            dstQuad[2] = x1; dstQuad[3] = y1
            dstQuad[4] = x2; dstQuad[5] = y2
            dstQuad[6] = x3; dstQuad[7] = y3
            if (!faceMatrix.setPolyToPoly(srcQuad, 0, dstQuad, 0, 4)) continue

            canvas.save()
            canvas.concat(faceMatrix)

            val inset = half * 0.055f
            val fTop = lerpColor(shadedBot, brightTop, (0.45f + shade * 0.55f).coerceIn(0f, 1f))
            val fBot = lerpColor(edgeRimDark, shadedBot, (0.50f + shade * 0.50f).coerceIn(0f, 1f))

            rect.set(-half + inset, -half + inset, half - inset, half - inset)
            facePaint.shader = LinearGradient(-half * 0.5f, -half, half * 0.5f, half, fTop, fBot, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(rect, corner * 0.90f, corner * 0.90f, facePaint)
            facePaint.shader = null

            // Crisp specular molded inner rim highlight
            borderPaint.color = AppTheme.withAlpha(0xFFFFFFFF.toInt(), (72 + shade * 95).toInt())
            borderPaint.strokeWidth = maxOf(1.2f, dieSize * 0.038f)
            canvas.drawRoundRect(rect, corner * 0.90f, corner * 0.90f, borderPaint)

            // Glossy studio top sheen
            sheenPaint.shader = LinearGradient(
                0f, -half + inset, 0f, half * 0.08f,
                AppTheme.withAlpha(0xFFFFFFFF.toInt(), (75 + shade * 90).toInt()),
                0x00FFFFFF,
                Shader.TileMode.CLAMP
            )
            rect.set(-half * 0.84f, -half * 0.84f, half * 0.84f, half * 0.08f)
            canvas.drawRoundRect(rect, corner * 0.70f, corner * 0.70f, sheenPaint)

            // Crisp snow-white dimpled pips on crimson face (Eye Safety aware)
            val basePipColor = AppTheme.dicePipColor
            val shadedPip = lerpColor(0xFFCBD5E1.toInt(), basePipColor, (0.68f + shade * 0.32f).coerceIn(0f, 1f))
            val pipAlpha = if (!canRoll && !isRolling) 232 else 255
            pipPaint.color = AppTheme.withAlpha(shadedPip, pipAlpha)
            pipRimPaint.color = AppTheme.withAlpha(edgeRimDark, (160 + shade * 60).toInt())

            val pr = if (f.value == 1) dieSize * 0.135f else dieSize * 0.104f
            val d = dieSize * 0.260f

            fun pip(px: Float, py: Float) {
                // Carved recess shadow rim under white pip
                canvas.drawCircle(px - pr * 0.08f, py - pr * 0.10f, pr * 1.06f, pipRimPaint)
                // Bright solid white pip circle
                canvas.drawCircle(px, py, pr, pipPaint)
                // Subtle top-left gloss dot
                canvas.drawCircle(px - pr * 0.22f, py - pr * 0.24f, pr * 0.22f, pipHighlight)
            }

            when (f.value) {
                1 -> pip(0f, 0f)
                2 -> { pip(-d, -d); pip(d, d) }
                3 -> { pip(-d, -d); pip(0f, 0f); pip(d, d) }
                4 -> { pip(-d, -d); pip(d, -d); pip(-d, d); pip(d, d) }
                5 -> { pip(-d, -d); pip(d, -d); pip(0f, 0f); pip(-d, d); pip(d, d) }
                6 -> { pip(-d, -d); pip(d, -d); pip(-d, 0f); pip(d, 0f); pip(-d, d); pip(d, d) }
            }

            canvas.restore()
        }
    }

    private fun lerpColor(c1: Int, c2: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val a = (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * f).toInt()
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * f).toInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * f).toInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * f).toInt()
        return Color.argb(a, r, g, b)
    }
}
