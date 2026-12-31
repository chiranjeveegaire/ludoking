package com.cg.ludo.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.cg.ludo.engine.AppThemeMode
import com.cg.ludo.engine.PlayerColor

/**
 * Centralized theme inspired by ludo3-nextJS (Dark Studio, Classic Light, and Eye Safety).
 */
object AppTheme {
    var mode: AppThemeMode = AppThemeMode.DARK

    val isLightSurface: Boolean get() = mode != AppThemeMode.DARK

    val bgTop: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF2B2D32.toInt()
            AppThemeMode.LIGHT -> 0xFFF1F5F9.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFFF4E9D4.toInt()
        }

    val bgMid: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF333333.toInt()
            AppThemeMode.LIGHT -> 0xFFE8EEF5.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFFECDEC0.toInt()
        }

    val bgBottom: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF24262A.toInt()
            AppThemeMode.LIGHT -> 0xFFDCE4EE.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFFE1CFA9.toInt()
        }

    val backdropGridLine: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0x26888C94
            AppThemeMode.LIGHT -> 0x2A64748B
            AppThemeMode.EYE_SAFETY -> 0x246B5237
        }

    val glassFill: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0x5E141518
            AppThemeMode.LIGHT -> 0xDDFFFFFF.toInt()
            AppThemeMode.EYE_SAFETY -> 0xCCFAF2E1.toInt()
        }

    val glassFillStrong: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0x8A181A1F.toInt()
            AppThemeMode.LIGHT -> 0xF5FFFFFF.toInt()
            AppThemeMode.EYE_SAFETY -> 0xEBFBF5E8.toInt()
        }

    val glassStroke: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0x38FFFFFF
            AppThemeMode.LIGHT -> 0x240F172A
            AppThemeMode.EYE_SAFETY -> 0x33785A32
        }

    val dividerColor: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0x22FFFFFF
            AppThemeMode.LIGHT -> 0x180F172A
            AppThemeMode.EYE_SAFETY -> 0x246B5237
        }

    val rippleColor: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0x38FFFFFF
            AppThemeMode.LIGHT -> 0x220F172A
            AppThemeMode.EYE_SAFETY -> 0x246B5237
        }

    val overlayScrim: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xB8090B10.toInt()
            AppThemeMode.LIGHT -> 0x800F172A.toInt()
            AppThemeMode.EYE_SAFETY -> 0x8C3B2A1A.toInt()
        }

    val dialogSurface: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xF51E2026.toInt()
            AppThemeMode.LIGHT -> 0xFAFFFFFF.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFAF7EBD5.toInt()
        }

    val textPrimary: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFFF8FAFC.toInt()
            AppThemeMode.LIGHT -> 0xFF0F172A.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF3A2D20.toInt()
        }

    val textSecondary: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFFD1D5DB.toInt()
            AppThemeMode.LIGHT -> 0xFF334155.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF564330.toInt()
        }

    val textMuted: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF9CA3AF.toInt()
            AppThemeMode.LIGHT -> 0xFF64748B.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF7B6349.toInt()
        }

    val accentGold: Int
        get() = when (mode) {
            AppThemeMode.EYE_SAFETY -> 0xFFC58F1C.toInt()
            else -> 0xFFDAA520.toInt()
        }

    val boardFrame: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF2F2F2F.toInt()
            AppThemeMode.LIGHT -> 0xFFD6DCE5.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF6E5438.toInt()
        }

    val boardFrameBevel: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF1A1A1D.toInt()
            AppThemeMode.LIGHT -> 0xFF94A3B8.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF473420.toInt()
        }

    val boardFrameBorder: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF4B4F58.toInt()
            AppThemeMode.LIGHT -> 0xFF475569.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF4F3B24.toInt()
        }

    val boardSurface: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF2F2F2F.toInt()
            AppThemeMode.LIGHT -> 0xFFE2E8F0.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF8C7150.toInt()
        }

    val trackTileFill: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF404040.toInt()
            AppThemeMode.LIGHT -> 0xFFFFFFFF.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFFF7EEDB.toInt()
        }

    val trackTileNeutralSafe: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF1A1A1A.toInt()
            AppThemeMode.LIGHT -> 0xFF1F2937.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF4A3724.toInt()
        }

    val boardCellAlt: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF353535.toInt()
            AppThemeMode.LIGHT -> 0xFFF1F5F9.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFFEEE2C8.toInt()
        }

    val boardGrid: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFF222222.toInt()
            AppThemeMode.LIGHT -> 0xFF334155.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFF5A442C.toInt()
        }

    val yardInnerCard: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0xFFFAFAFA.toInt()
            AppThemeMode.LIGHT -> 0xFFFAFAFA.toInt()
            AppThemeMode.EYE_SAFETY -> 0xFFFBF4E5.toInt()
        }

    val slotRingColor: Int
        get() = when (mode) {
            AppThemeMode.EYE_SAFETY -> 0xFF9C8365.toInt()
            else -> 0xFFA0A0A0.toInt()
        }

    val starColor: Int
        get() = 0xFFFFFFFF.toInt()

    // Signature ludo3-nextJS crimson red high-res 3D dice palette
    val diceTop: Int
        get() = when (mode) {
            AppThemeMode.EYE_SAFETY -> 0xFFC2413D.toInt()
            else -> 0xFFE61E43.toInt()
        }

    val diceBottom: Int
        get() = when (mode) {
            AppThemeMode.EYE_SAFETY -> 0xFF8B2522.toInt()
            else -> 0xFFA30D29.toInt()
        }

    val diceEdge: Int
        get() = when (mode) {
            AppThemeMode.EYE_SAFETY -> 0xFF741F1C.toInt()
            else -> 0xFF880B22.toInt()
        }

    val diceEdgeDark: Int
        get() = when (mode) {
            AppThemeMode.EYE_SAFETY -> 0xFF47110F.toInt()
            else -> 0xFF4C0512.toInt()
        }

    val dicePipColor: Int
        get() = when (mode) {
            AppThemeMode.EYE_SAFETY -> 0xFFFDF6E7.toInt()
            else -> 0xFFFFFFFF.toInt()
        }

    val diceHighlightGreen: Int
        get() = 0xFF00FF00.toInt()

    val orbAlpha: Int
        get() = when (mode) {
            AppThemeMode.DARK -> 0x22
            AppThemeMode.LIGHT -> 0x1A
            AppThemeMode.EYE_SAFETY -> 0x14
        }

    fun primary(color: PlayerColor): Int = when (mode) {
        AppThemeMode.EYE_SAFETY -> when (color) {
            PlayerColor.BLUE -> 0xFF2D6FA3.toInt()
            PlayerColor.RED -> 0xFFC74642.toInt()
            PlayerColor.GREEN -> 0xFF2E8A52.toInt()
            PlayerColor.YELLOW -> 0xFFD4A024.toInt()
        }
        AppThemeMode.LIGHT -> when (color) {
            PlayerColor.BLUE -> 0xFF1E90FF.toInt()
            PlayerColor.RED -> 0xFFEF4444.toInt()
            PlayerColor.GREEN -> 0xFF16A34A.toInt()
            PlayerColor.YELLOW -> 0xFFF5B800.toInt()
        }
        AppThemeMode.DARK -> when (color) {
            // Exact ludo3-nextJS Dark Studio colors
            PlayerColor.BLUE -> 0xFF4169E1.toInt()
            PlayerColor.RED -> 0xFFDC143C.toInt()
            PlayerColor.GREEN -> 0xFF228B22.toInt()
            PlayerColor.YELLOW -> 0xFFDAA520.toInt()
        }
    }

    fun dark(color: PlayerColor): Int = when (mode) {
        AppThemeMode.EYE_SAFETY -> when (color) {
            PlayerColor.BLUE -> 0xFF1E4F76.toInt()
            PlayerColor.RED -> 0xFF942B28.toInt()
            PlayerColor.GREEN -> 0xFF1F633A.toInt()
            PlayerColor.YELLOW -> 0xFFA37912.toInt()
        }
        else -> when (color) {
            PlayerColor.BLUE -> 0xFF27429C.toInt()
            PlayerColor.RED -> 0xFF9E0B28.toInt()
            PlayerColor.GREEN -> 0xFF145E14.toInt()
            PlayerColor.YELLOW -> 0xFF9C720A.toInt()
        }
    }

    fun light(color: PlayerColor): Int = when (mode) {
        AppThemeMode.EYE_SAFETY -> when (color) {
            PlayerColor.BLUE -> 0xFFD4E4F0.toInt()
            PlayerColor.RED -> 0xFFF2D6D5.toInt()
            PlayerColor.GREEN -> 0xFFD4EAD9.toInt()
            PlayerColor.YELLOW -> 0xFFF5E6B8.toInt()
        }
        else -> when (color) {
            PlayerColor.BLUE -> 0xFFDCE6FF.toInt()
            PlayerColor.RED -> 0xFFFFDCE2.toInt()
            PlayerColor.GREEN -> 0xFFD4F5D4.toInt()
            PlayerColor.YELLOW -> 0xFFFFF2C6.toInt()
        }
    }

    fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    fun dp(ctx: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, ctx.resources.displayMetrics).toInt()

    fun dpF(ctx: Context, value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, ctx.resources.displayMetrics)

    fun glassCardBg(ctx: Context, radiusDp: Float = 20f, fill: Int = glassFill, stroke: Int = glassStroke): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(ctx, radiusDp)
            setColor(fill)
            setStroke(dp(ctx, 1f).coerceAtLeast(1), stroke)
        }

    fun glassRipple(
        ctx: Context,
        radiusDp: Float = 16f,
        fill: Int = glassFill,
        stroke: Int = glassStroke,
        ripple: Int = rippleColor
    ): RippleDrawable {
        val content = glassCardBg(ctx, radiusDp, fill, stroke)
        val mask = GradientDrawable().apply {
            cornerRadius = dpF(ctx, radiusDp)
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(ripple), content, mask)
    }

    fun gradientButtonRipple(
        ctx: Context,
        startColor: Int,
        endColor: Int,
        radiusDp: Float = 18f,
        strokeColor: Int = glassStroke
    ): RippleDrawable {
        val content = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(startColor, endColor)
        ).apply {
            cornerRadius = dpF(ctx, radiusDp)
            setStroke(dp(ctx, 1f).coerceAtLeast(1), strokeColor)
        }
        val mask = GradientDrawable().apply {
            cornerRadius = dpF(ctx, radiusDp)
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    fun pillBadge(ctx: Context, fill: Int, stroke: Int, radiusDp: Float = 999f): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dpF(ctx, radiusDp)
            setColor(fill)
            setStroke(dp(ctx, 1f).coerceAtLeast(1), stroke)
        }

    fun makeText(
        ctx: Context,
        text: String,
        sizeSp: Float,
        color: Int = textPrimary,
        bold: Boolean = false,
        medium: Boolean = false,
        center: Boolean = false
    ): TextView = TextView(ctx).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        typeface = when {
            bold -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            medium -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else -> Typeface.SANS_SERIF
        }
        if (center) gravity = Gravity.CENTER
        includeFontPadding = false
    }

    fun makeIconButton(
        ctx: Context,
        iconType: IconType,
        contentDesc: String,
        tint: Int = textPrimary,
        bgFill: Int = glassFill,
        onClick: () -> Unit
    ): View {
        val size = dp(ctx, 48f)
        return LinearLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(size, size)
            gravity = Gravity.CENTER
            background = glassRipple(ctx, 14f, bgFill, glassStroke)
            isClickable = true
            isFocusable = true
            contentDescription = contentDesc
            setOnClickListener { onClick() }
            addView(
                IconView(ctx, iconType, tint).apply {
                    val iSize = dp(ctx, 21f)
                    layoutParams = LinearLayout.LayoutParams(iSize, iSize)
                }
            )
        }
    }
}
