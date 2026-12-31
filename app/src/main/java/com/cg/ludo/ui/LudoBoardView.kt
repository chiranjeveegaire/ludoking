package com.cg.ludo.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import com.cg.ludo.engine.BoardPaths
import com.cg.ludo.engine.CapturedInfo
import com.cg.ludo.engine.Coord
import com.cg.ludo.engine.GameState
import com.cg.ludo.engine.MoveOption
import com.cg.ludo.engine.PlayerColor
import com.cg.ludo.engine.Token
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Custom Canvas 15x15 3D-slab Ludo board faithful to ludo3-nextJS:
 * - Beveled 3D slab base (#2F2F2F in Dark) with separated elevated square track tiles (#404040)
 * - 4 dark neutral safe tiles (#1A1A1A) + 4 colored entry safe tiles with solid white stars
 * - Minimalist corner yards with #FAFAFA pad, double-ring circular slots, and centered player name
 * - Clean 4-triangle center finish area and 3D stepped-cylinder/sphere figurine pawns with #00FF00 movable halo
 */
class LudoBoardView(context: Context) : View(context) {

    var onTokenTap: ((tokenId: Int) -> Unit)? = null
    var onStepHop: (() -> Unit)? = null

    private var state: GameState? = null
    private var legalMoveTokenIds: Set<Int> = emptySet()
    private var allowTouch: Boolean = false
    private var hapticsEnabled: Boolean = true
    private var isTilted3D: Boolean = false

    // Geometry computed dynamically in onSizeChanged / onDraw
    private var frameLeft = 0f
    private var frameTop = 0f
    private var frameSize = 0f
    private var boardLeft = 0f
    private var boardTop = 0f
    private var boardSize = 0f
    private var cell = 0f

    // Reusable drawing primitives
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val rect = RectF()
    private val path = Path()

    // Animations
    private var pulsePhase = 0f
    private var pulseAnimator: ValueAnimator? = null
    private var moveAnimator: ValueAnimator? = null
    private var effectAnimator: ValueAnimator? = null

    private data class AnimTokenPos(val gx: Float, val gy: Float, val lift: Float)
    private val animOverrides = HashMap<String, AnimTokenPos>()

    private data class RingBurst(val gx: Float, val gy: Float, val color: Int, var progress: Float)
    private val bursts = mutableListOf<RingBurst>()

    private data class Confetti(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val size: Float,
        val color: Int,
        var rot: Float,
        val vRot: Float
    )
    private val confetti = mutableListOf<Confetti>()
    private var lastConfettiNs = 0L

    private data class HitTarget(val tokenId: Int, val cx: Float, val cy: Float)
    private val hitTargets = mutableListOf<HitTarget>()

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "Ludo game board"
    }

    fun setCamera3DTilt(enabled: Boolean, animate: Boolean = true) {
        isTilted3D = enabled
        val dist = resources.displayMetrics.density * 9000f
        cameraDistance = dist
        val targetRot = if (enabled) 16f else 0f
        val targetScale = if (enabled) 0.94f else 1f
        if (animate) {
            animate().rotationX(targetRot).scaleX(targetScale).scaleY(targetScale).setDuration(260L).start()
        } else {
            rotationX = targetRot
            scaleX = targetScale
            scaleY = targetScale
        }
    }

    fun setGameState(
        newState: GameState,
        legalMoves: List<MoveOption>,
        interactive: Boolean,
        haptics: Boolean
    ) {
        state = newState
        legalMoveTokenIds = if (interactive) legalMoves.map { it.tokenId }.toSet() else emptySet()
        allowTouch = interactive && legalMoveTokenIds.isNotEmpty()
        hapticsEnabled = haptics
        updatePulseState()
        invalidate()
    }

    fun clearAnimations() {
        moveAnimator?.cancel()
        moveAnimator = null
        animOverrides.clear()
        bursts.clear()
        confetti.clear()
        invalidate()
    }

    fun animateMoveSequence(
        movedToken: Token,
        fromStep: Int,
        stepPath: List<Coord>,
        captured: List<CapturedInfo>,
        reachedHome: Boolean,
        fast: Boolean,
        onComplete: () -> Unit
    ) {
        moveAnimator?.cancel()
        allowTouch = false
        legalMoveTokenIds = emptySet()
        updatePulseState()

        val startGrid = if (fromStep < 0) {
            val slots = BoardPaths.YARD_POSITIONS.getValue(movedToken.color)
            slots[movedToken.id.coerceIn(0, slots.lastIndex)]
        } else {
            val c = BoardPaths.coordForStep(movedToken.color, fromStep)
            if (c != null) (c.x + 0.5f) to (c.y + 0.5f)
            else BoardPaths.YARD_POSITIONS.getValue(movedToken.color)[movedToken.id.coerceIn(0, 3)]
        }

        val waypoints = mutableListOf(startGrid)
        for (i in stepPath.indices) {
            val c = stepPath[i]
            val isLastHome = reachedHome && i == stepPath.lastIndex
            if (isLastHome) {
                waypoints.add(BoardPaths.FINISH_ANCHORS.getValue(movedToken.color))
            } else {
                waypoints.add((c.x + 0.5f) to (c.y + 0.5f))
            }
        }

        val segments = (waypoints.size - 1).coerceAtLeast(1)
        val perStepMs = if (fast) 75L else 125L
        val durationMs = (segments * perStepMs).coerceIn(140L, 760L)

        var lastHopIdx = -1
        moveAnimator = ValueAnimator.ofFloat(0f, segments.toFloat()).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                val t = va.animatedValue as Float
                val idx = t.toInt().coerceIn(0, segments - 1)
                if (idx != lastHopIdx) {
                    lastHopIdx = idx
                    onStepHop?.invoke()
                }
                val frac = (t - idx).coerceIn(0f, 1f)
                val a = waypoints[idx]
                val b = waypoints[idx + 1]
                val gx = a.first + (b.first - a.first) * frac
                val gy = a.second + (b.second - a.second) * frac
                val lift = sin(frac * Math.PI).toFloat() * 0.42f
                animOverrides[movedToken.key] = AnimTokenPos(gx, gy, lift)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: Animator) {
                    animOverrides.remove(movedToken.key)
                    if (cancelled) return
                    val endPos = waypoints.last()
                    if (reachedHome) {
                        spawnBurst(endPos.first, endPos.second, AppTheme.primary(movedToken.color))
                    }
                    if (captured.isNotEmpty()) {
                        spawnBurst(endPos.first, endPos.second, AppTheme.accentGold)
                        animateCaptures(captured, fast, onComplete)
                    } else {
                        invalidate()
                        onComplete()
                    }
                }
            })
            start()
        }
    }

    private fun animateCaptures(captured: List<CapturedInfo>, fast: Boolean, onComplete: () -> Unit) {
        val paths = captured.associate { info ->
            val pts = mutableListOf<Pair<Float, Float>>()
            val c = BoardPaths.coordForStep(info.token.color, info.token.step)
            if (c != null) pts.add((c.x + 0.5f) to (c.y + 0.5f))
            for (rc in info.returnPath) {
                pts.add((rc.x + 0.5f) to (rc.y + 0.5f))
            }
            val slots = BoardPaths.YARD_POSITIONS.getValue(info.token.color)
            val yardPt = slots[info.token.id.coerceIn(0, slots.lastIndex)]
            if (pts.isEmpty()) pts.add(yardPt)
            pts.add(yardPt)
            info.token.key to pts
        }

        val maxLen = paths.values.maxOfOrNull { (it.size - 1).coerceAtLeast(1) } ?: 1
        val baseDur = ((maxLen * if (fast) 16L else 26L)).coerceIn(220L, if (fast) 360L else 580L)

        moveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = baseDur
            interpolator = DecelerateInterpolator()
            addUpdateListener { va ->
                val p = va.animatedValue as Float
                for (info in captured) {
                    val key = info.token.key
                    val pts = paths.getValue(key)
                    val segs = (pts.size - 1).coerceAtLeast(1)
                    val scaled = p * segs
                    val idx = scaled.toInt().coerceIn(0, segs - 1)
                    val frac = (scaled - idx).coerceIn(0f, 1f)
                    val a = pts[idx]
                    val b = pts[idx + 1]
                    val isFinalYardHop = idx == segs - 1
                    val lift = if (isFinalYardHop) sin(frac * Math.PI).toFloat() * 0.65f else 0.14f
                    animOverrides[key] = AnimTokenPos(
                        gx = a.first + (b.first - a.first) * frac,
                        gy = a.second + (b.second - a.second) * frac,
                        lift = lift
                    )
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: Animator) {
                    for (info in captured) {
                        animOverrides.remove(info.token.key)
                    }
                    invalidate()
                    if (!cancelled) onComplete()
                }
            })
            start()
        }
    }

    fun triggerWinnerConfetti() {
        confetti.clear()
        val colors = intArrayOf(
            AppTheme.primary(PlayerColor.BLUE),
            AppTheme.primary(PlayerColor.RED),
            AppTheme.primary(PlayerColor.GREEN),
            AppTheme.primary(PlayerColor.YELLOW),
            0xFFFFFFFF.toInt(),
            AppTheme.accentGold
        )
        val w = width.toFloat().coerceAtLeast(300f)
        repeat(56) {
            confetti.add(
                Confetti(
                    x = Random.nextFloat() * w,
                    y = -Random.nextFloat() * w * 0.4f,
                    vx = (Random.nextFloat() - 0.5f) * 140f,
                    vy = 130f + Random.nextFloat() * 210f,
                    size = AppTheme.dpF(context, 4f + Random.nextFloat() * 5f),
                    color = colors[Random.nextInt(colors.size)],
                    rot = Random.nextFloat() * 360f,
                    vRot = (Random.nextFloat() - 0.5f) * 300f
                )
            )
        }
        lastConfettiNs = System.nanoTime()
        ensureEffectLoop()
    }

    private fun spawnBurst(gx: Float, gy: Float, color: Int) {
        bursts.add(RingBurst(gx, gy, color, 0f))
        ensureEffectLoop()
    }

    private fun ensureEffectLoop() {
        if (effectAnimator != null || !isAttachedToWindow) return
        lastConfettiNs = System.nanoTime()
        effectAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val now = System.nanoTime()
                val dt = ((now - lastConfettiNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastConfettiNs = now

                val it = bursts.iterator()
                while (it.hasNext()) {
                    val b = it.next()
                    b.progress += dt * 1.9f
                    if (b.progress >= 1f) it.remove()
                }

                val h = height.toFloat().coerceAtLeast(300f)
                val w = width.toFloat().coerceAtLeast(300f)
                val cit = confetti.iterator()
                while (cit.hasNext()) {
                    val c = cit.next()
                    c.x += c.vx * dt
                    c.y += c.vy * dt
                    c.vy += 110f * dt
                    c.rot += c.vRot * dt
                    if (c.y > h + 40f || c.x < -60f || c.x > w + 60f) cit.remove()
                }

                invalidate()
                if (bursts.isEmpty() && confetti.isEmpty()) {
                    effectAnimator?.cancel()
                    effectAnimator = null
                }
            }
            start()
        }
    }

    private fun updatePulseState() {
        val shouldPulse = state != null && isAttachedToWindow
        if (shouldPulse) {
            if (pulseAnimator == null) {
                pulseAnimator = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
                    duration = 1250L
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = LinearInterpolator()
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
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updatePulseState()
    }

    override fun onDetachedFromWindow() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        moveAnimator?.cancel()
        moveAnimator = null
        effectAnimator?.cancel()
        effectAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val size = when {
            w > 0 && h > 0 -> minOf(w, h)
            w > 0 -> w
            h > 0 -> h
            else -> AppTheme.dp(context, 340f)
        }
        setMeasuredDimension(size, size)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val avail = minOf(w, h).toFloat()
        val outerPad = AppTheme.dpF(context, 4f)
        frameSize = (avail - outerPad * 2f).coerceAtLeast(1f)
        frameLeft = (w - frameSize) / 2f
        frameTop = (h - frameSize) / 2f - AppTheme.dpF(context, 2f)
        val bezel = frameSize * 0.022f
        boardSize = frameSize - bezel * 2f
        boardLeft = frameLeft + bezel
        boardTop = frameTop + bezel
        cell = boardSize / BoardPaths.GRID_SIZE
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP && allowTouch && hitTargets.isNotEmpty()) {
            val tapX = event.x
            val tapY = event.y
            val maxHitDist = maxOf(cell * 0.92f, AppTheme.dpF(context, 26f))
            var bestId = -1
            var bestDist = maxHitDist
            for (ht in hitTargets) {
                val d = hypot((tapX - ht.cx).toDouble(), (tapY - ht.cy).toDouble()).toFloat()
                if (d < bestDist) {
                    bestDist = d
                    bestId = ht.tokenId
                }
            }
            if (bestId >= 0) {
                if (hapticsEnabled) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
                performClick()
                onTokenTap?.invoke(bestId)
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (cell <= 0f) return

        drawBoardSlab(canvas)
        drawSeparatedTrackTiles(canvas)
        drawHomeRunTiles(canvas)
        drawSafeZoneStars(canvas)
        drawCenterTriangles(canvas)
        drawMinimalCornerYards(canvas)
        drawBursts(canvas)
        drawSteppedPawns(canvas)
        drawConfetti(canvas)
    }

    /**
     * Thick 3D beveled board slab (#2F2F2F in Dark) mimicking ludo3-nextJS boxGeometry [15, 0.3, 15].
     */
    private fun drawBoardSlab(canvas: Canvas) {
        val frameRadius = frameSize * 0.032f
        val slabDepth = maxOf(4f, frameSize * 0.018f)

        // Drop shadow under slab
        rect.set(frameLeft, frameTop + slabDepth * 1.45f, frameLeft + frameSize, frameTop + frameSize + slabDepth * 1.65f)
        paint.shader = null
        paint.color = 0x5C000000
        canvas.drawRoundRect(rect, frameRadius, frameRadius, paint)

        // 3D bottom thickness lip
        rect.set(frameLeft, frameTop + slabDepth, frameLeft + frameSize, frameTop + frameSize + slabDepth)
        paint.color = AppTheme.boardFrameBevel
        canvas.drawRoundRect(rect, frameRadius, frameRadius, paint)

        // Main board slab top surface
        rect.set(frameLeft, frameTop, frameLeft + frameSize, frameTop + frameSize)
        paint.color = AppTheme.boardFrame
        canvas.drawRoundRect(rect, frameRadius, frameRadius, paint)

        strokePaint.color = AppTheme.boardFrameBorder
        strokePaint.strokeWidth = maxOf(1.2f, AppTheme.dpF(context, 1.5f))
        canvas.drawRoundRect(rect, frameRadius, frameRadius, strokePaint)

        // Inner board surface
        rect.set(boardLeft, boardTop, boardLeft + boardSize, boardTop + boardSize)
        paint.color = AppTheme.boardSurface
        canvas.drawRect(rect, paint)
    }

    /**
     * Separated elevated 0.90 x 0.90 track tiles matching ludo3-nextJS PlayingTrack.
     */
    private fun drawSeparatedTrackTiles(canvas: Canvas) {
        val gap = cell * 0.055f
        val tileRadius = cell * 0.10f
        val startByCoord = BoardPaths.START_COORDS.entries.associate { (c, coord) -> coord to c }
        val showStartColorSafe = state?.settings?.safeStartSquares != false

        for (coord in BoardPaths.GENERAL_TRACK) {
            val l = cellLeft(coord.x) + gap
            val t = cellTop(coord.y) + gap
            val r = cellLeft(coord.x + 1) - gap
            val b = cellTop(coord.y + 1) - gap
            rect.set(l, t, r, b)

            val startColor = startByCoord[coord]
            val isNeutralSafe = coord in BoardPaths.STAR_SAFE_COORDS
            val tileColor = when {
                startColor != null -> AppTheme.primary(startColor)
                isNeutralSafe -> AppTheme.trackTileNeutralSafe
                else -> AppTheme.trackTileFill
            }

            // Subtle 3D raised bevel underneath each tile
            paint.shader = LinearGradient(
                l, t, r, b,
                blendLight(tileColor, if (isNeutralSafe) 0.08f else 0.10f),
                tileColor,
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rect, tileRadius, tileRadius, paint)
            paint.shader = null

            strokePaint.color = if (startColor != null && showStartColorSafe) {
                0x66FFFFFF
            } else {
                AppTheme.boardGrid
            }
            strokePaint.strokeWidth = maxOf(0.9f, cell * 0.032f)
            canvas.drawRoundRect(rect, tileRadius, tileRadius, strokePaint)
        }
    }

    /**
     * Colored Home Run lanes (0.86 x 0.86 elevated squares) matching ludo3-nextJS homeRuns.
     */
    private fun drawHomeRunTiles(canvas: Canvas) {
        val gap = cell * 0.075f
        val tileRadius = cell * 0.10f
        for ((color, cols) in BoardPaths.HOME_COLUMN) {
            val base = AppTheme.primary(color)
            val hi = blendLight(base, 0.14f)
            for (i in 0 until 5) {
                val c = cols[i]
                val l = cellLeft(c.x) + gap
                val t = cellTop(c.y) + gap
                val r = cellLeft(c.x + 1) - gap
                val b = cellTop(c.y + 1) - gap
                rect.set(l, t, r, b)
                paint.shader = LinearGradient(l, t, r, b, hi, base, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(rect, tileRadius, tileRadius, paint)
                paint.shader = null
                strokePaint.color = 0x44FFFFFF
                strokePaint.strokeWidth = maxOf(0.9f, cell * 0.028f)
                canvas.drawRoundRect(rect, tileRadius, tileRadius, strokePaint)
            }
        }
    }

    /**
     * Crisp white stars on all 8 safe zones (4 colored start tiles + 4 dark neutral tiles),
     * plus clean white travel chevrons on start tiles.
     */
    private fun drawSafeZoneStars(canvas: Canvas) {
        val showStartStars = state?.settings?.safeStartSquares != false
        for ((color, coord) in BoardPaths.START_COORDS) {
            val cx = cellCenterX(coord.x)
            val cy = cellCenterY(coord.y)
            if (showStartStars) {
                drawSolidFivePointStar(canvas, cx, cy, cell * 0.30f, cell * 0.13f, Color.WHITE)
            }
            // Subtle directional travel chevron
            val angle = when (color) {
                PlayerColor.BLUE -> -90f
                PlayerColor.RED -> 0f
                PlayerColor.GREEN -> 90f
                PlayerColor.YELLOW -> 180f
            }
            val cr = cell * (if (showStartStars) 0.12f else 0.22f)
            strokePaint.color = Color.WHITE
            strokePaint.strokeWidth = maxOf(1.3f, cell * 0.055f)
            strokePaint.strokeCap = Paint.Cap.ROUND
            strokePaint.strokeJoin = Paint.Join.ROUND
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angle)
            if (showStartStars) canvas.translate(cell * 0.32f, 0f)
            path.reset()
            path.moveTo(-cr * 0.25f, -cr * 0.65f)
            path.lineTo(cr * 0.45f, 0f)
            path.lineTo(-cr * 0.25f, cr * 0.65f)
            canvas.drawPath(path, strokePaint)
            canvas.restore()
        }

        for (coord in BoardPaths.STAR_SAFE_COORDS) {
            drawSolidFivePointStar(canvas, cellCenterX(coord.x), cellCenterY(coord.y), cell * 0.31f, cell * 0.135f, AppTheme.starColor)
        }
    }

    private fun drawSolidFivePointStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        fillCol: Int
    ) {
        path.reset()
        val points = 5
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) outerR else innerR
            val ang = Math.toRadians(i * (180.0 / points) - 90.0)
            val px = cx + (cos(ang) * r).toFloat()
            val py = cy + (sin(ang) * r).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        paint.shader = null
        paint.color = fillCol
        canvas.drawPath(path, paint)
    }

    /**
     * Clean modern 4-triangle finish center faithful to ludo3-nextJS CenterArea.
     */
    private fun drawCenterTriangles(canvas: Canvas) {
        val left = cellLeft(6)
        val top = cellTop(6)
        val right = cellLeft(9)
        val bottom = cellTop(9)
        val cx = (left + right) * 0.5f
        val cy = (top + bottom) * 0.5f

        drawTriangle(canvas, left, top, cx, cy, left, bottom, PlayerColor.RED, left, cy, cx, cy)
        drawTriangle(canvas, left, top, right, top, cx, cy, PlayerColor.GREEN, cx, top, cx, cy)
        drawTriangle(canvas, right, top, right, bottom, cx, cy, PlayerColor.YELLOW, right, cy, cx, cy)
        drawTriangle(canvas, left, bottom, cx, cy, right, bottom, PlayerColor.BLUE, cx, bottom, cx, cy)

        strokePaint.color = AppTheme.boardGrid
        strokePaint.strokeWidth = maxOf(1.4f, cell * 0.052f)
        strokePaint.strokeCap = Paint.Cap.SQUARE
        canvas.drawLine(left, top, right, bottom, strokePaint)
        canvas.drawLine(right, top, left, bottom, strokePaint)
        canvas.drawRect(left, top, right, bottom, strokePaint)
    }

    private fun drawTriangle(
        canvas: Canvas,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        color: PlayerColor,
        gx1: Float, gy1: Float,
        gx2: Float, gy2: Float
    ) {
        path.reset()
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
        path.lineTo(x3, y3)
        path.close()
        val base = AppTheme.primary(color)
        paint.shader = LinearGradient(gx1, gy1, gx2, gy2, blendLight(base, 0.14f), AppTheme.dark(color), Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.shader = null
    }

    /**
     * Minimalist 6x6 colored yard with #FAFAFA 4.5x4.5 white inner pad, #A0A0A0/#FFFFFF circular
     * slots, and player name centered directly inside the white yard square (from ludo3-nextJS).
     */
    private fun drawMinimalCornerYards(canvas: Canvas) {
        val currentColor = state?.currentPlayer?.color
        val playersByColor = state?.players?.associateBy { it.color } ?: emptyMap()
        val pulse = (sin(pulsePhase.toDouble()).toFloat() + 1f) * 0.5f

        drawYard(canvas, 0, 0, PlayerColor.RED, playersByColor[PlayerColor.RED]?.name, PlayerColor.RED in playersByColor, currentColor == PlayerColor.RED && state?.isGameOver == false, pulse)
        drawYard(canvas, 9, 0, PlayerColor.GREEN, playersByColor[PlayerColor.GREEN]?.name, PlayerColor.GREEN in playersByColor, currentColor == PlayerColor.GREEN && state?.isGameOver == false, pulse)
        drawYard(canvas, 0, 9, PlayerColor.BLUE, playersByColor[PlayerColor.BLUE]?.name, PlayerColor.BLUE in playersByColor, currentColor == PlayerColor.BLUE && state?.isGameOver == false, pulse)
        drawYard(canvas, 9, 9, PlayerColor.YELLOW, playersByColor[PlayerColor.YELLOW]?.name, PlayerColor.YELLOW in playersByColor, currentColor == PlayerColor.YELLOW && state?.isGameOver == false, pulse)
    }

    private fun drawYard(
        canvas: Canvas,
        gx: Int,
        gy: Int,
        color: PlayerColor,
        playerName: String?,
        isActiveSeat: Boolean,
        isCurrentTurn: Boolean,
        pulse: Float
    ) {
        val gap = cell * 0.04f
        val left = cellLeft(gx) + gap
        val top = cellTop(gy) + gap
        val size = cell * 6f - gap * 2f
        val baseCol = AppTheme.primary(color)
        val hiCol = blendLight(baseCol, 0.12f)
        val outerR = cell * 0.24f

        // 6x6 colored yard slab
        rect.set(left, top, left + size, top + size)
        paint.shader = LinearGradient(left, top, left + size, top + size, hiCol, baseCol, Shader.TileMode.CLAMP)
        paint.alpha = if (isActiveSeat) 235 else 110
        canvas.drawRoundRect(rect, outerR, outerR, paint)
        paint.shader = null
        paint.alpha = 255

        strokePaint.color = AppTheme.boardGrid
        strokePaint.strokeWidth = maxOf(1.2f, cell * 0.04f)
        canvas.drawRoundRect(rect, outerR, outerR, strokePaint)

        // Clean #FAFAFA white center square (4.5/6 ratio from ludo3-nextJS)
        val inset = cell * 0.76f
        val innerR = cell * 0.20f
        val cardLeft = left + inset
        val cardTop = top + inset
        val cardRight = left + size - inset
        val cardBottom = top + size - inset

        if (isCurrentTurn) {
            strokePaint.color = AppTheme.withAlpha(0xFFFFFFFF.toInt(), (165 + pulse * 90).toInt())
            strokePaint.strokeWidth = cell * (0.14f + pulse * 0.06f)
            val glowInset = cell * 0.36f
            rect.set(left + glowInset, top + glowInset, left + size - glowInset, top + size - glowInset)
            canvas.drawRoundRect(rect, cell * 0.30f, cell * 0.30f, strokePaint)
        }

        rect.set(cardLeft, cardTop, cardRight, cardBottom)
        paint.color = if (isActiveSeat) AppTheme.yardInnerCard else AppTheme.boardCellAlt
        canvas.drawRoundRect(rect, innerR, innerR, paint)
        strokePaint.color = if (isActiveSeat) 0x33000000 else 0x22000000
        strokePaint.strokeWidth = maxOf(1f, cell * 0.03f)
        canvas.drawRoundRect(rect, innerR, innerR, strokePaint)

        // 4 circular double-ring slots (#A0A0A0 base + #FFFFFF inner circle from ludo3-nextJS)
        val slots = BoardPaths.YARD_POSITIONS.getValue(color)
        val outerSlotR = cell * 0.56f
        val innerSlotR = cell * 0.42f
        for ((sx, sy) in slots) {
            val px = boardLeft + sx * cell
            val py = boardTop + sy * cell

            paint.shader = null
            paint.color = if (isActiveSeat) AppTheme.slotRingColor else 0x88999999.toInt()
            canvas.drawCircle(px, py, outerSlotR, paint)

            paint.color = if (isActiveSeat) Color.WHITE else 0xCCEEEEEE.toInt()
            canvas.drawCircle(px, py, innerSlotR, paint)
        }

        // Modern centered player label inside the white square (matching ludo3-nextJS HomeAreas <Text>)
        val label = playerName ?: color.label
        val labelCx = (cardLeft + cardRight) * 0.5f
        val labelCy = (cardTop + cardBottom) * 0.5f
        textPaint.color = if (isActiveSeat) 0xFF111827.toInt() else 0x77475569
        textPaint.textSize = cell * 0.50f
        val maxTextW = (cardRight - cardLeft) * 0.72f
        while (textPaint.measureText(label) > maxTextW && textPaint.textSize > cell * 0.28f) {
            textPaint.textSize *= 0.9f
        }
        val fm = textPaint.fontMetrics
        val baseline = labelCy - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(label, labelCx, baseline, textPaint)
    }

    private fun drawBursts(canvas: Canvas) {
        for (b in bursts) {
            val cx = boardLeft + b.gx * cell
            val cy = boardTop + b.gy * cell
            val r = cell * (0.35f + b.progress * 1.45f)
            strokePaint.color = AppTheme.withAlpha(b.color, ((1f - b.progress) * 230).toInt())
            strokePaint.strokeWidth = maxOf(2f, cell * (0.12f * (1f - b.progress)))
            canvas.drawCircle(cx, cy, r, strokePaint)
        }
    }

    private fun drawSteppedPawns(canvas: Canvas) {
        val st = state ?: return
        hitTargets.clear()

        data class DrawableToken(val token: Token, val gx: Float, val gy: Float, val lift: Float, val movable: Boolean)

        val currentColor = st.currentPlayer.color
        val staticGroups = LinkedHashMap<String, MutableList<DrawableToken>>()
        val animatingList = mutableListOf<DrawableToken>()

        for (player in st.players) {
            for (token in player.tokens) {
                val movable = allowTouch && token.color == currentColor && token.id in legalMoveTokenIds
                val override = animOverrides[token.key]
                if (override != null) {
                    animatingList.add(DrawableToken(token, override.gx, override.gy, override.lift, false))
                } else {
                    val (gx, gy) = BoardPaths.visualPosition(token)
                    val groupKey = if (token.isLocked) {
                        "yard_${token.key}"
                    } else if (token.isHome) {
                        "home_${token.color.name}"
                    } else {
                        val c = BoardPaths.coordForStep(token.color, token.step)
                        if (c != null) "cell_${c.x}_${c.y}" else "yard_${token.key}"
                    }
                    staticGroups.getOrPut(groupKey) { mutableListOf() }
                        .add(DrawableToken(token, gx, gy, 0f, movable))
                }
            }
        }

        val pulse = (sin(pulsePhase.toDouble()).toFloat() + 1f) * 0.5f

        for ((groupKey, list) in staticGroups) {
            val count = list.size
            val isHomeGroup = groupKey.startsWith("home_")
            val tokenRadius = when {
                isHomeGroup -> cell * 0.24f
                count == 1 -> cell * 0.36f
                count == 2 -> cell * 0.31f
                else -> cell * 0.27f
            }

            val ordered = list.sortedWith(compareBy<DrawableToken> { if (it.movable) 1 else 0 }.thenBy { it.gy })
            for (i in ordered.indices) {
                val dt = ordered[i]
                val (ox, oy) = stackOffset(i, count, cell, isHomeGroup)
                val cx = boardLeft + dt.gx * cell + ox
                val cy = boardTop + dt.gy * cell + oy
                val bounceY = if (dt.movable) -pulse * cell * 0.14f else 0f
                drawSteppedPawn(canvas, cx, cy + bounceY, tokenRadius, dt.token.color, dt.movable, pulse)
                if (dt.movable) {
                    hitTargets.add(HitTarget(dt.token.id, cx, cy))
                }
            }
        }

        for (dt in animatingList) {
            val cx = boardLeft + dt.gx * cell
            val groundY = boardTop + dt.gy * cell
            val cy = groundY - dt.lift * cell
            val shadowScale = (1f - dt.lift * 0.42f).coerceIn(0.58f, 1f)
            paint.shader = null
            paint.color = 0x55000000
            rect.set(
                cx - cell * 0.34f * shadowScale,
                groundY + cell * 0.04f,
                cx + cell * 0.34f * shadowScale,
                groundY + cell * 0.24f * shadowScale
            )
            canvas.drawOval(rect, paint)
            drawSteppedPawn(canvas, cx, cy, cell * 0.38f, dt.token.color, false, 0f)
        }
    }

    private fun stackOffset(index: Int, count: Int, cellSize: Float, isHomeGroup: Boolean): Pair<Float, Float> {
        if (count <= 1) return 0f to 0f
        if (isHomeGroup) {
            val d = cellSize * 0.19f
            return when (index) {
                0 -> -d to -d * 0.5f
                1 -> d to -d * 0.5f
                2 -> -d to d * 0.65f
                else -> d to d * 0.65f
            }
        }
        val d = cellSize * 0.18f
        return when (count) {
            2 -> if (index == 0) (-d to -d * 0.35f) else (d to d * 0.35f)
            3 -> {
                val ang = Math.toRadians(index * 120.0 - 90.0)
                (cos(ang) * d).toFloat() to (sin(ang) * d).toFloat()
            }
            else -> {
                val ang = Math.toRadians(index * (360.0 / count) - 45.0)
                (cos(ang) * d * 1.12f).toFloat() to (sin(ang) * d * 1.12f).toFloat()
            }
        }
    }

    /**
     * Renders ludo3-nextJS's 3D stepped pawn (cylinder base -> tapered body -> neck -> sphere head)
     * with the bright #00FF00 movable highlight ring beneath active pawns.
     */
    private fun drawSteppedPawn(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        color: PlayerColor,
        movable: Boolean,
        pulse: Float
    ) {
        if (r <= 0f) return
        val base = AppTheme.primary(color)
        val deep = AppTheme.dark(color)
        val hi = blendLight(base, 0.38f)
        val baseY = cy + r * 0.32f

        // 1. Bright #00FF00 glowing cylinder halo beneath movable pawns (from ludo3-nextJS)
        if (movable) {
            val haloR = r * (1.30f + pulse * 0.34f)
            paint.shader = RadialGradient(
                cx, baseY - r * 0.06f, haloR,
                AppTheme.withAlpha(AppTheme.diceHighlightGreen, (175 + pulse * 75).toInt()),
                AppTheme.withAlpha(AppTheme.diceHighlightGreen, 0),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, baseY - r * 0.06f, haloR, paint)
            paint.shader = null

            strokePaint.color = AppTheme.withAlpha(AppTheme.diceHighlightGreen, (210 + pulse * 45).toInt())
            strokePaint.strokeWidth = maxOf(2f, r * 0.18f)
            canvas.drawOval(
                RectF(cx - r * (1.08f + pulse * 0.14f), baseY - r * 0.44f, cx + r * (1.08f + pulse * 0.14f), baseY + r * 0.32f),
                strokePaint
            )
        }

        // 2. Contact ground shadow
        paint.shader = null
        paint.color = 0x5C000000
        rect.set(cx - r * 0.94f, baseY - r * 0.24f, cx + r * 0.94f, baseY + r * 0.34f)
        canvas.drawOval(rect, paint)

        // 3. Stepped base cylinder disk (args [0.25, 0.30, 0.12])
        paint.shader = LinearGradient(cx - r, baseY, cx + r, baseY, hi, deep, Shader.TileMode.CLAMP)
        rect.set(cx - r * 0.88f, baseY - r * 0.36f, cx + r * 0.88f, baseY + r * 0.24f)
        canvas.drawOval(rect, paint)
        paint.shader = null
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = maxOf(1.4f, r * 0.10f)
        canvas.drawOval(rect, strokePaint)

        // 4. Tapered body cone/cylinder + neck collar
        val neckY = cy - r * 0.46f
        path.reset()
        path.moveTo(cx - r * 0.66f, baseY - r * 0.08f)
        path.lineTo(cx - r * 0.44f, neckY + r * 0.14f)
        path.lineTo(cx - r * 0.28f, neckY)
        path.lineTo(cx + r * 0.28f, neckY)
        path.lineTo(cx + r * 0.44f, neckY + r * 0.14f)
        path.lineTo(cx + r * 0.66f, baseY - r * 0.08f)
        path.close()

        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = maxOf(1.5f, r * 0.16f)
        strokePaint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(path, strokePaint)

        paint.shader = LinearGradient(cx - r * 0.65f, neckY, cx + r * 0.65f, baseY, hi, deep, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.shader = null
        strokePaint.color = 0xAA0F172A.toInt()
        strokePaint.strokeWidth = maxOf(1f, r * 0.065f)
        canvas.drawPath(path, strokePaint)

        // 5. Spherical glossy pawn head (args [0.14])
        val headCy = cy - r * 0.72f
        val headR = r * 0.56f
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = maxOf(1.5f, r * 0.16f)
        canvas.drawCircle(cx, headCy, headR, strokePaint)

        paint.shader = RadialGradient(
            cx - headR * 0.30f, headCy - headR * 0.30f, (headR * 1.65f).coerceAtLeast(1f),
            hi, deep,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, headCy, headR, paint)
        paint.shader = null

        strokePaint.color = 0xAA0F172A.toInt()
        strokePaint.strokeWidth = maxOf(1f, r * 0.065f)
        canvas.drawCircle(cx, headCy, headR, strokePaint)

        // Specular gloss dot on sphere top-left
        paint.color = 0xB8FFFFFF.toInt()
        canvas.drawCircle(cx - headR * 0.34f, headCy - headR * 0.34f, headR * 0.24f, paint)
    }

    private fun blendLight(color: Int, factor: Float): Int {
        val f = factor.coerceIn(0f, 1f)
        val r = (Color.red(color) + (255 - Color.red(color)) * f).toInt()
        val g = (Color.green(color) + (255 - Color.green(color)) * f).toInt()
        val b = (Color.blue(color) + (255 - Color.blue(color)) * f).toInt()
        return Color.rgb(r, g, b)
    }

    private fun drawConfetti(canvas: Canvas) {
        if (confetti.isEmpty()) return
        for (c in confetti) {
            canvas.save()
            canvas.translate(c.x, c.y)
            canvas.rotate(c.rot)
            paint.shader = null
            paint.color = c.color
            rect.set(-c.size / 2f, -c.size * 0.32f, c.size / 2f, c.size * 0.32f)
            canvas.drawRoundRect(rect, c.size * 0.15f, c.size * 0.15f, paint)
            canvas.restore()
        }
    }

    private fun cellLeft(gx: Int): Float = boardLeft + gx * cell
    private fun cellTop(gy: Int): Float = boardTop + gy * cell
    private fun cellCenterX(gx: Int): Float = boardLeft + (gx + 0.5f) * cell
    private fun cellCenterY(gy: Int): Float = boardTop + (gy + 0.5f) * cell
}
