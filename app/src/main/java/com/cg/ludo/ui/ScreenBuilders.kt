package com.cg.ludo.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.cg.ludo.engine.AppThemeMode
import com.cg.ludo.engine.Difficulty
import com.cg.ludo.engine.GameMode
import com.cg.ludo.engine.GameSettings
import com.cg.ludo.engine.GameState
import com.cg.ludo.engine.GameVariant
import com.cg.ludo.engine.LudoEngine
import com.cg.ludo.engine.Player
import com.cg.ludo.engine.PlayerColor
import com.cg.ludo.engine.PlayerSlotConfig
import com.cg.ludo.engine.PlayerType

data class CornerPodViews(
    val root: LinearLayout,
    val diceTray: FrameLayout,
    val timerBar: View
)

object ScreenBuilders {

    fun themeIcon(mode: AppThemeMode): IconType = when (mode) {
        AppThemeMode.LIGHT -> IconType.SUN
        AppThemeMode.DARK -> IconType.MOON
        AppThemeMode.EYE_SAFETY -> IconType.EYE
    }

    private fun centeredWrap(ctx: Context, inner: View, maxWidthDp: Float = 520f): View {
        val outer = FrameLayout(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        }
        val dm = ctx.resources.displayMetrics
        val availDp = dm.widthPixels / dm.density
        val w = if (availDp > maxWidthDp + 24f) AppTheme.dp(ctx, maxWidthDp) else MATCH_PARENT
        inner.layoutParams = FrameLayout.LayoutParams(w, MATCH_PARENT, Gravity.CENTER_HORIZONTAL)
        outer.addView(inner)
        return outer
    }

    fun buildHomeScreen(
        ctx: Context,
        savedGame: GameState?,
        themeMode: AppThemeMode,
        variant: GameVariant,
        onCycleTheme: () -> Unit,
        onVariantChange: (GameVariant) -> Unit,
        onResume: () -> Unit,
        onPlay: () -> Unit,
        onPvP: () -> Unit,
        onPvC: () -> Unit,
        onSettings: () -> Unit,
        onAbout: () -> Unit
    ): View {
        val scroll = ScrollView(ctx).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(AppTheme.dp(ctx, 22f), AppTheme.dp(ctx, 14f), AppTheme.dp(ctx, 22f), AppTheme.dp(ctx, 22f))
        }

        // Minimal top-right 1-tap theme switcher chip
        val topRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        }
        val themeBtn = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = AppTheme.dp(ctx, 48f)
            setPadding(AppTheme.dp(ctx, 14f), 0, AppTheme.dp(ctx, 14f), 0)
            background = AppTheme.glassRipple(ctx, 999f)
            isClickable = true
            isFocusable = true
            contentDescription = "Theme: ${themeMode.label}. Tap to switch."
            setOnClickListener { onCycleTheme() }
            addView(
                IconView(ctx, themeIcon(themeMode), AppTheme.textPrimary).apply {
                    val sz = AppTheme.dp(ctx, 18f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = AppTheme.dp(ctx, 7f) }
                }
            )
            addView(AppTheme.makeText(ctx, themeMode.label, 12.5f, AppTheme.textPrimary, medium = true))
        }
        topRow.addView(themeBtn)
        root.addView(topRow)

        root.addView(View(ctx), LinearLayout.LayoutParams(1, 0, 0.7f))

        // Clean emblem scales gently on small vs large displays
        val emblemDp = ((minOf(ctx.resources.displayMetrics.widthPixels, ctx.resources.displayMetrics.heightPixels) / ctx.resources.displayMetrics.density) * 0.25f)
            .coerceIn(78f, 114f)
        root.addView(
            LogoEmblemView(ctx).apply {
                val sz = AppTheme.dp(ctx, emblemDp)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { bottomMargin = AppTheme.dp(ctx, 14f) }
                contentDescription = "Ludo emblem"
            }
        )

        root.addView(AppTheme.makeText(ctx, "Ludo", 42f, AppTheme.textPrimary, bold = true, center = true))
        root.addView(
            AppTheme.makeText(ctx, "Clean offline board game", 14f, AppTheme.textMuted, medium = true, center = true).apply {
                setPadding(0, AppTheme.dp(ctx, 4f), 0, AppTheme.dp(ctx, 26f))
            }
        )

        val btnCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        }

        if (savedGame != null && !savedGame.isGameOver) {
            val green = AppTheme.primary(PlayerColor.GREEN)
            val resumeCard = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = AppTheme.glassRipple(ctx, 18f, AppTheme.withAlpha(green, 42), AppTheme.withAlpha(green, 140))
                setPadding(AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 13f), AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 13f))
                minimumHeight = AppTheme.dp(ctx, 60f)
                isClickable = true
                isFocusable = true
                setOnClickListener { onResume() }
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    bottomMargin = AppTheme.dp(ctx, 10f)
                }
            }
            val tCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            }
            tCol.addView(AppTheme.makeText(ctx, "Resume Game", 16f, AppTheme.textPrimary, bold = true))
            tCol.addView(
                AppTheme.makeText(ctx, "${savedGame.players.size}P • ${savedGame.currentPlayer.name}'s turn", 12f, AppTheme.textSecondary)
            )
            resumeCard.addView(tCol)
            for (p in savedGame.players) {
                resumeCard.addView(
                    colorDot(ctx, AppTheme.primary(p.color), 10f).apply {
                        layoutParams = LinearLayout.LayoutParams(AppTheme.dp(ctx, 10f), AppTheme.dp(ctx, 10f)).apply {
                            marginStart = AppTheme.dp(ctx, 4f)
                        }
                    }
                )
            }
            btnCol.addView(resumeCard)
        }

        btnCol.addView(
            segmentedRow(ctx, GameVariant.entries.map { if (it == GameVariant.CLASSIC) "Classic Ludo" else "Quick (1 Token)" }, variant.ordinal) {
                onVariantChange(GameVariant.entries[it])
            }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    bottomMargin = AppTheme.dp(ctx, 10f)
                }
            }
        )

        btnCol.addView(
            makePrimaryButton(ctx, "Play ${variant.label}", if (variant == GameVariant.QUICK) "Fast 1-token sprint" else "Standard 4-token match", IconType.PLAY, onPlay).apply {
                (layoutParams as LinearLayout.LayoutParams).bottomMargin = AppTheme.dp(ctx, 10f)
            }
        )

        val modeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                bottomMargin = AppTheme.dp(ctx, 10f)
            }
        }
        modeRow.addView(
            makeCompactTile(ctx, "vs Player", IconType.USERS, onPvP).apply {
                layoutParams = LinearLayout.LayoutParams(0, AppTheme.dp(ctx, 56f), 1f).apply { marginEnd = AppTheme.dp(ctx, 5f) }
            }
        )
        modeRow.addView(
            makeCompactTile(ctx, "vs Bot", IconType.BOT, onPvC).apply {
                layoutParams = LinearLayout.LayoutParams(0, AppTheme.dp(ctx, 56f), 1f).apply { marginStart = AppTheme.dp(ctx, 5f) }
            }
        )
        btnCol.addView(modeRow)

        val utilRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        }
        utilRow.addView(
            makeCompactTile(ctx, "Settings", IconType.SETTINGS, onSettings).apply {
                layoutParams = LinearLayout.LayoutParams(0, AppTheme.dp(ctx, 52f), 1f).apply { marginEnd = AppTheme.dp(ctx, 5f) }
            }
        )
        utilRow.addView(
            makeCompactTile(ctx, "About", IconType.INFO, onAbout).apply {
                layoutParams = LinearLayout.LayoutParams(0, AppTheme.dp(ctx, 52f), 1f).apply { marginStart = AppTheme.dp(ctx, 5f) }
            }
        )
        btnCol.addView(utilRow)

        root.addView(btnCol)
        root.addView(View(ctx), LinearLayout.LayoutParams(1, 0, 1.0f))

        root.addView(
            AppTheme.makeText(ctx, "Developer: CG  •  Offline  •  v1.1.0", 12f, AppTheme.textMuted, medium = true, center = true).apply {
                setPadding(0, AppTheme.dp(ctx, 14f), 0, 0)
            }
        )

        scroll.addView(root)
        return centeredWrap(ctx, scroll)
    }

    fun buildSetupScreen(
        ctx: Context,
        mode: GameMode,
        variant: GameVariant,
        playerCount: Int,
        configs: List<PlayerSlotConfig>,
        difficulty: Difficulty,
        onBack: () -> Unit,
        onModeChange: (GameMode) -> Unit,
        onVariantChange: (GameVariant) -> Unit,
        onCountChange: (Int) -> Unit,
        onCycleColor: (Int) -> Unit,
        onToggleType: (Int) -> Unit,
        onRename: (Int) -> Unit,
        onDifficultyChange: (Difficulty) -> Unit,
        onStart: () -> Unit
    ): View {
        val outer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 10f), AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 16f))
        }
        outer.addView(buildHeader(ctx, "Match Setup", onBack))

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, AppTheme.dp(ctx, 6f), 0, AppTheme.dp(ctx, 14f))
        }

        content.addView(sectionLabel(ctx, "GAMEPLAY"))
        content.addView(
            segmentedRow(ctx, listOf("Classic (4 Tokens)", "Quick (1 Token)"), variant.ordinal) {
                onVariantChange(GameVariant.entries[it])
            }
        )

        content.addView(sectionLabel(ctx, "MODE"))
        content.addView(
            segmentedRow(ctx, listOf("Player vs Player", "Player vs Computer"), if (mode == GameMode.PVP) 0 else 1) {
                onModeChange(if (it == 0) GameMode.PVP else GameMode.PVC)
            }
        )

        content.addView(sectionLabel(ctx, "PLAYERS"))
        content.addView(
            segmentedRow(ctx, listOf("2 Players", "3 Players", "4 Players"), (playerCount - 2).coerceIn(0, 2)) {
                onCountChange(it + 2)
            }
        )

        content.addView(sectionLabel(ctx, "COLOURS & SEATS"))
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = AppTheme.glassCardBg(ctx, 18f)
            setPadding(AppTheme.dp(ctx, 10f), AppTheme.dp(ctx, 6f), AppTheme.dp(ctx, 10f), AppTheme.dp(ctx, 6f))
        }
        configs.forEachIndexed { idx, slot ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = AppTheme.dp(ctx, 56f)
            }
            val colorBtn = FrameLayout(ctx).apply {
                val sz = AppTheme.dp(ctx, 48f)
                layoutParams = LinearLayout.LayoutParams(sz, sz)
                isClickable = true
                isFocusable = true
                contentDescription = "Change ${slot.name} color"
                background = AppTheme.glassRipple(ctx, 12f, Color.TRANSPARENT, Color.TRANSPARENT)
                setOnClickListener { onCycleColor(idx) }
                addView(
                    View(ctx).apply {
                        val ds = AppTheme.dp(ctx, 26f)
                        layoutParams = FrameLayout.LayoutParams(ds, ds, Gravity.CENTER)
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(AppTheme.primary(slot.color))
                            setStroke(AppTheme.dp(ctx, 2f), Color.WHITE)
                        }
                    }
                )
            }
            row.addView(colorBtn)

            val nameBox = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                minimumHeight = AppTheme.dp(ctx, 48f)
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                background = AppTheme.glassRipple(ctx, 10f, Color.TRANSPARENT, Color.TRANSPARENT)
                setPadding(AppTheme.dp(ctx, 6f), 0, AppTheme.dp(ctx, 6f), 0)
                setOnClickListener { onRename(idx) }
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = AppTheme.dp(ctx, 4f) }
                addView(AppTheme.makeText(ctx, slot.name, 15f, AppTheme.textPrimary, bold = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                addView(AppTheme.makeText(ctx, slot.color.label, 11.5f, AppTheme.textMuted))
            }
            row.addView(nameBox)

            val isBot = slot.type == PlayerType.BOT
            val chipTint = if (isBot) AppTheme.primary(PlayerColor.YELLOW) else AppTheme.primary(PlayerColor.BLUE)
            val typeChip = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                minimumWidth = AppTheme.dp(ctx, 84f)
                minimumHeight = AppTheme.dp(ctx, 48f)
                setPadding(AppTheme.dp(ctx, 12f), 0, AppTheme.dp(ctx, 12f), 0)
                background = AppTheme.glassRipple(ctx, 12f, AppTheme.withAlpha(chipTint, 38), AppTheme.withAlpha(chipTint, 120))
                isClickable = true
                isFocusable = true
                setOnClickListener { onToggleType(idx) }
                addView(IconView(ctx, if (isBot) IconType.BOT else IconType.HUMAN, AppTheme.textPrimary).apply {
                    val sz = AppTheme.dp(ctx, 16f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = AppTheme.dp(ctx, 5f) }
                })
                addView(AppTheme.makeText(ctx, if (isBot) "Bot" else "Human", 12.5f, AppTheme.textPrimary, bold = true))
            }
            row.addView(typeChip)
            card.addView(row)
            if (idx < configs.lastIndex) card.addView(divider(ctx))
        }
        content.addView(card)

        if (configs.any { it.type == PlayerType.BOT }) {
            content.addView(sectionLabel(ctx, "AI DIFFICULTY"))
            content.addView(
                segmentedRow(ctx, Difficulty.entries.map { it.label }, difficulty.ordinal) {
                    onDifficultyChange(Difficulty.entries[it])
                }
            )
        }

        scroll.addView(content)
        outer.addView(scroll)

        val startBtn = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = AppTheme.gradientButtonRipple(
                ctx, AppTheme.primary(PlayerColor.GREEN), AppTheme.dark(PlayerColor.GREEN), 16f, 0x44FFFFFF
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { onStart() }
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, AppTheme.dp(ctx, 54f)).apply {
                topMargin = AppTheme.dp(ctx, 8f)
            }
            addView(IconView(ctx, IconType.PLAY, Color.WHITE).apply {
                val sz = AppTheme.dp(ctx, 19f)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = AppTheme.dp(ctx, 8f) }
            })
            addView(AppTheme.makeText(ctx, "Start Game", 16.5f, Color.WHITE, bold = true))
        }
        outer.addView(startBtn)
        return centeredWrap(ctx, outer)
    }

    fun buildSettingsScreen(
        ctx: Context,
        settings: GameSettings,
        onBack: () -> Unit,
        onUpdate: (GameSettings) -> Unit
    ): View {
        val outer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 10f), AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 16f))
        }
        outer.addView(buildHeader(ctx, "Settings", onBack))

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, AppTheme.dp(ctx, 6f), 0, AppTheme.dp(ctx, 16f))
        }

        content.addView(sectionLabel(ctx, "THEME"))
        content.addView(
            segmentedRow(ctx, AppThemeMode.entries.map { it.label }, settings.themeMode.ordinal) {
                onUpdate(settings.copy(themeMode = AppThemeMode.entries[it]))
            }
        )

        content.addView(sectionLabel(ctx, "AI DIFFICULTY"))
        content.addView(
            segmentedRow(ctx, Difficulty.entries.map { it.label }, settings.difficulty.ordinal) {
                onUpdate(settings.copy(difficulty = Difficulty.entries[it]))
            }
        )

        content.addView(sectionLabel(ctx, "RULES"))
        val rulesCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = AppTheme.glassCardBg(ctx, 18f)
            setPadding(AppTheme.dp(ctx, 14f), AppTheme.dp(ctx, 4f), AppTheme.dp(ctx, 14f), AppTheme.dp(ctx, 4f))
        }
        rulesCard.addView(toggleRow(ctx, "Three Sixes Penalty", "Skip turn on 3 sixes in a row", settings.threeSixesPenalty) {
            onUpdate(settings.copy(threeSixesPenalty = it))
        })
        rulesCard.addView(divider(ctx))
        rulesCard.addView(toggleRow(ctx, "Bonus Roll on Capture", "Extra turn when capturing a token", settings.extraTurnOnCapture) {
            onUpdate(settings.copy(extraTurnOnCapture = it))
        })
        rulesCard.addView(divider(ctx))
        rulesCard.addView(toggleRow(ctx, "Bonus Roll on Home", "Extra turn when finishing a token", settings.extraTurnOnHome) {
            onUpdate(settings.copy(extraTurnOnHome = it))
        })
        rulesCard.addView(divider(ctx))
        rulesCard.addView(toggleRow(ctx, "Safe Start Squares", "Protect tokens on start cells", settings.safeStartSquares) {
            onUpdate(settings.copy(safeStartSquares = it))
        })
        rulesCard.addView(divider(ctx))
        rulesCard.addView(toggleRow(ctx, "Safe Pair Stacks", "Two own tokens on a cell can't be captured", settings.safePairs) {
            onUpdate(settings.copy(safePairs = it))
        })
        rulesCard.addView(divider(ctx))
        rulesCard.addView(toggleRow(ctx, "Auto-Play Timer (12s)", "Auto-roll & move when turn clock runs out", settings.turnTimerEnabled) {
            onUpdate(settings.copy(turnTimerEnabled = it))
        })
        content.addView(rulesCard)

        content.addView(sectionLabel(ctx, "FEEL & AUDIO"))
        val feelCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = AppTheme.glassCardBg(ctx, 18f)
            setPadding(AppTheme.dp(ctx, 14f), AppTheme.dp(ctx, 4f), AppTheme.dp(ctx, 14f), AppTheme.dp(ctx, 4f))
        }
        feelCard.addView(toggleRow(ctx, "Sound Effects", "Dice rattle, hop clicks, captures & wins", settings.soundEnabled) {
            onUpdate(settings.copy(soundEnabled = it))
        })
        feelCard.addView(divider(ctx))
        feelCard.addView(toggleRow(ctx, "Haptic Feedback", "Subtle vibration on dice & moves", settings.hapticsEnabled) {
            onUpdate(settings.copy(hapticsEnabled = it))
        })
        feelCard.addView(divider(ctx))
        feelCard.addView(toggleRow(ctx, "Fast Animations", "Quicker dice & token movement", settings.fastAnimations) {
            onUpdate(settings.copy(fastAnimations = it))
        })
        content.addView(feelCard)

        scroll.addView(content)
        outer.addView(scroll)
        return centeredWrap(ctx, outer)
    }

    fun buildAboutScreen(ctx: Context, onBack: () -> Unit): View {
        val outer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 10f), AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 16f))
        }
        outer.addView(buildHeader(ctx, "About", onBack))

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, AppTheme.dp(ctx, 8f), 0, AppTheme.dp(ctx, 18f))
        }

        val infoCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = AppTheme.glassCardBg(ctx, 20f)
            setPadding(AppTheme.dp(ctx, 20f), AppTheme.dp(ctx, 22f), AppTheme.dp(ctx, 20f), AppTheme.dp(ctx, 22f))
            addView(LogoEmblemView(ctx).apply {
                val sz = AppTheme.dp(ctx, 68f)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { bottomMargin = AppTheme.dp(ctx, 10f) }
            })
            addView(AppTheme.makeText(ctx, "Ludo", 24f, AppTheme.textPrimary, bold = true, center = true))
            addView(AppTheme.makeText(ctx, "Developer: CG", 14.5f, AppTheme.primary(PlayerColor.BLUE), bold = true, center = true).apply {
                setPadding(0, AppTheme.dp(ctx, 4f), 0, AppTheme.dp(ctx, 2f))
            })
            addView(AppTheme.makeText(ctx, "Version 1.1.0  •  com.cg.ludo", 12f, AppTheme.textMuted, center = true).apply {
                setPadding(0, 0, 0, AppTheme.dp(ctx, 10f))
            })
            addView(
                AppTheme.makeText(
                    ctx,
                    "Offline 3D-styled Ludo with crimson dice, separated studio track, Light / Dark / Eye Safety themes, adaptive layout, and zero permissions.",
                    13f, AppTheme.textSecondary, center = true
                ).apply { setLineSpacing(0f, 1.25f) }
            )
        }
        content.addView(infoCard)

        content.addView(sectionLabel(ctx, "HOW TO PLAY"))
        content.addView(
            textCard(
                ctx,
                "• Classic (4 tokens) or Quick (1 starter token out, first home wins).\n" +
                    "• The 3D crimson dice auto-glides to the active corner pod — or drag & flick it anywhere!\n" +
                    "• Roll a 6 to unlock a token and earn a bonus roll.\n" +
                    "• Star & start squares (plus same-color pairs when enabled) protect tokens.\n" +
                    "• Capture single opponents on shared tiles to send them back and earn a bonus roll."
            )
        )

        content.addView(sectionLabel(ctx, "ATTRIBUTION"))
        content.addView(
            textCard(
                ctx,
                "Visual board/dice design and gameplay inspired by ludo3-nextJS (github.com/anwholesquare/ludo3-nextJS, MIT) and LibreLudo (github.com/priyanshurav/libreludo, AGPL-3.0). Independently implemented in native Kotlin."
            )
        )

        scroll.addView(content)
        outer.addView(scroll)
        return centeredWrap(ctx, outer)
    }

    fun buildPauseOverlay(
        ctx: Context,
        themeMode: AppThemeMode,
        isTilted3D: Boolean,
        onResume: () -> Unit,
        onRestart: () -> Unit,
        onToggleTilt: () -> Unit,
        onCycleTheme: () -> Unit,
        onSettings: () -> Unit,
        onMainMenu: () -> Unit
    ): View {
        val backdrop = FrameLayout(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            setBackgroundColor(AppTheme.overlayScrim)
            isClickable = true
            isFocusable = true
        }
        val dm = ctx.resources.displayMetrics
        val cardW = minOf(dm.widthPixels - AppTheme.dp(ctx, 48f), AppTheme.dp(ctx, 360f))
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = AppTheme.glassCardBg(ctx, 24f, AppTheme.dialogSurface, AppTheme.glassStroke)
            setPadding(AppTheme.dp(ctx, 20f), AppTheme.dp(ctx, 22f), AppTheme.dp(ctx, 20f), AppTheme.dp(ctx, 18f))
            layoutParams = FrameLayout.LayoutParams(cardW, WRAP_CONTENT, Gravity.CENTER)
        }
        card.addView(AppTheme.makeText(ctx, "Paused", 22f, AppTheme.textPrimary, bold = true, center = true))
        card.addView(AppTheme.makeText(ctx, "Match auto-saved locally", 12f, AppTheme.textMuted, center = true).apply {
            setPadding(0, AppTheme.dp(ctx, 4f), 0, AppTheme.dp(ctx, 16f))
        })

        card.addView(overlayButton(ctx, "Resume", AppTheme.primary(PlayerColor.BLUE), AppTheme.dark(PlayerColor.BLUE), Color.WHITE, onResume))
        card.addView(overlayButton(ctx, "View: ${if (isTilted3D) "3D Perspective" else "Top Down"}", AppTheme.glassFillStrong, AppTheme.glassFill, AppTheme.textPrimary, onToggleTilt))
        card.addView(overlayButton(ctx, "Theme: ${themeMode.label}", AppTheme.glassFillStrong, AppTheme.glassFill, AppTheme.textPrimary, onCycleTheme))
        card.addView(overlayButton(ctx, "Restart", AppTheme.glassFillStrong, AppTheme.glassFill, AppTheme.textPrimary, onRestart))
        card.addView(overlayButton(ctx, "Settings", AppTheme.glassFillStrong, AppTheme.glassFill, AppTheme.textPrimary, onSettings))
        val red = AppTheme.primary(PlayerColor.RED)
        card.addView(overlayButton(ctx, "Main Menu", AppTheme.withAlpha(red, 36), AppTheme.withAlpha(red, 24), red, onMainMenu))

        backdrop.addView(card)
        return backdrop
    }

    fun buildWinnerOverlay(
        ctx: Context,
        state: GameState,
        onPlayAgain: () -> Unit,
        onMainMenu: () -> Unit
    ): View {
        val winnerPlayer = state.players.firstOrNull { it.color == state.winner } ?: state.players.first()
        val winnerColor = winnerPlayer.color

        val backdrop = FrameLayout(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            setBackgroundColor(AppTheme.overlayScrim)
            isClickable = true
            isFocusable = true
        }
        val dm = ctx.resources.displayMetrics
        val cardW = minOf(dm.widthPixels - AppTheme.dp(ctx, 44f), AppTheme.dp(ctx, 380f))
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = AppTheme.glassCardBg(ctx, 26f, AppTheme.dialogSurface, AppTheme.withAlpha(AppTheme.primary(winnerColor), 160))
            setPadding(AppTheme.dp(ctx, 20f), AppTheme.dp(ctx, 22f), AppTheme.dp(ctx, 20f), AppTheme.dp(ctx, 20f))
            layoutParams = FrameLayout.LayoutParams(cardW, WRAP_CONTENT, Gravity.CENTER)
        }

        val trophy = FrameLayout(ctx).apply {
            val sz = AppTheme.dp(ctx, 64f)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply { bottomMargin = AppTheme.dp(ctx, 10f) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(AppTheme.withAlpha(AppTheme.accentGold, 45))
                setStroke(AppTheme.dp(ctx, 2f), AppTheme.accentGold)
            }
            addView(IconView(ctx, IconType.TROPHY, AppTheme.accentGold).apply {
                val isz = AppTheme.dp(ctx, 34f)
                layoutParams = FrameLayout.LayoutParams(isz, isz, Gravity.CENTER)
            })
        }
        card.addView(trophy)
        card.addView(AppTheme.makeText(ctx, "${winnerPlayer.name} Wins!", 24f, AppTheme.textPrimary, bold = true, center = true))
        card.addView(AppTheme.makeText(ctx, "${winnerColor.label} Team", 12.5f, AppTheme.textMuted, center = true).apply {
            setPadding(0, AppTheme.dp(ctx, 2f), 0, AppTheme.dp(ctx, 14f))
        })

        val standings = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = AppTheme.glassCardBg(ctx, 14f)
            setPadding(AppTheme.dp(ctx, 12f), AppTheme.dp(ctx, 8f), AppTheme.dp(ctx, 12f), AppTheme.dp(ctx, 8f))
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = AppTheme.dp(ctx, 16f) }
        }
        val ranked = state.finishOrder + state.players.map { it.color }.filter { it !in state.finishOrder }
        ranked.forEachIndexed { idx, col ->
            val p = state.players.firstOrNull { it.color == col } ?: return@forEachIndexed
            standings.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, AppTheme.dp(ctx, 5f), 0, AppTheme.dp(ctx, 5f))
                addView(AppTheme.makeText(ctx, LudoEngine.ordinal(idx + 1), 13f, if (idx == 0) AppTheme.accentGold else AppTheme.textMuted, bold = true).apply {
                    layoutParams = LinearLayout.LayoutParams(AppTheme.dp(ctx, 40f), WRAP_CONTENT)
                })
                addView(colorDot(ctx, AppTheme.primary(col), 11f).apply {
                    layoutParams = LinearLayout.LayoutParams(AppTheme.dp(ctx, 11f), AppTheme.dp(ctx, 11f)).apply { marginEnd = AppTheme.dp(ctx, 8f) }
                })
                addView(AppTheme.makeText(ctx, p.name, 14f, AppTheme.textPrimary, bold = idx == 0).apply {
                    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                })
                addView(AppTheme.makeText(ctx, "${p.homeCount}/${state.tokensToWin}", 12f, AppTheme.textMuted, medium = true))
            })
        }
        card.addView(standings)
        card.addView(overlayButton(ctx, "Play Again", AppTheme.primary(PlayerColor.GREEN), AppTheme.dark(PlayerColor.GREEN), Color.WHITE, onPlayAgain))
        card.addView(overlayButton(ctx, "Main Menu", AppTheme.glassFillStrong, AppTheme.glassFill, AppTheme.textPrimary, onMainMenu))

        backdrop.addView(card)
        return backdrop
    }

    fun buildCornerPod(
        ctx: Context,
        player: Player?,
        color: PlayerColor,
        traySideRight: Boolean,
        traySizePx: Int,
        isCurrent: Boolean,
        rank: Int?,
        tokensToWin: Int,
        onTrayTap: () -> Unit
    ): CornerPodViews {
        val col = AppTheme.primary(color)
        val trayBox = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(traySizePx, traySizePx)
            background = AppTheme.pillBadge(
                ctx,
                fill = if (isCurrent) AppTheme.withAlpha(col, if (AppTheme.isLightSurface) 34 else 68) else AppTheme.withAlpha(AppTheme.glassFill, 120),
                stroke = if (isCurrent) col else AppTheme.glassStroke,
                radiusDp = 12f
            )
            isClickable = isCurrent
            isFocusable = isCurrent
            contentDescription = "${color.label} corner dice tray"
            setOnClickListener { if (isCurrent) onTrayTap() }
            if (isCurrent && player != null) {
                addView(colorDot(ctx, AppTheme.withAlpha(col, 90), 8f).apply {
                    layoutParams = FrameLayout.LayoutParams(AppTheme.dp(ctx, 8f), AppTheme.dp(ctx, 8f), Gravity.CENTER)
                })
            }
        }

        val infoCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                if (traySideRight) marginEnd = AppTheme.dp(ctx, 6f) else marginStart = AppTheme.dp(ctx, 6f)
            }
        }

        val timerBar = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, AppTheme.dp(ctx, 3f)).apply {
                topMargin = AppTheme.dp(ctx, 3f)
            }
            visibility = View.GONE
            setBackgroundColor(col)
        }

        if (player != null) {
            val topLine = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topLine.addView(
                IconView(ctx, if (player.type == PlayerType.BOT) IconType.BOT else IconType.HUMAN, if (isCurrent) col else AppTheme.textSecondary).apply {
                    val sz = AppTheme.dp(ctx, 13f)
                    layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = AppTheme.dp(ctx, 4f) }
                }
            )
            topLine.addView(AppTheme.makeText(ctx, player.name, 11.5f, AppTheme.textPrimary, bold = isCurrent, medium = !isCurrent).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            })
            infoCol.addView(topLine)

            val subRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, AppTheme.dp(ctx, 3f), 0, 0)
            }
            if (rank != null) {
                subRow.addView(AppTheme.makeText(ctx, LudoEngine.ordinal(rank), 10.5f, AppTheme.accentGold, bold = true))
            } else {
                repeat(tokensToWin.coerceIn(1, 4)) { idx ->
                    val done = idx < player.homeCount
                    subRow.addView(
                        View(ctx).apply {
                            val ds = AppTheme.dp(ctx, 7f)
                            layoutParams = LinearLayout.LayoutParams(ds, ds).apply { marginEnd = AppTheme.dp(ctx, 3f) }
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(if (done) col else AppTheme.dividerColor)
                                setStroke(AppTheme.dp(ctx, 1f), if (done) Color.WHITE else col)
                            }
                        }
                    )
                }
            }
            infoCol.addView(subRow)
            infoCol.addView(timerBar)
        } else {
            infoCol.addView(AppTheme.makeText(ctx, "Open", 11f, AppTheme.textMuted, center = true))
        }

        val pod = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            alpha = if (player == null) 0.40f else if (rank != null) 0.72f else 1f
            setPadding(AppTheme.dp(ctx, 6f), AppTheme.dp(ctx, 5f), AppTheme.dp(ctx, 6f), AppTheme.dp(ctx, 5f))
            background = AppTheme.pillBadge(
                ctx,
                fill = if (isCurrent) AppTheme.withAlpha(col, if (AppTheme.isLightSurface) 36 else 74) else AppTheme.glassFill,
                stroke = if (isCurrent) col else AppTheme.withAlpha(col, 90),
                radiusDp = 14f
            )
            if (traySideRight) {
                addView(infoCol)
                addView(trayBox)
            } else {
                addView(trayBox)
                addView(infoCol)
            }
        }
        return CornerPodViews(pod, trayBox, timerBar)
    }

    private fun buildHeader(ctx: Context, title: String, onBack: () -> Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, AppTheme.dp(ctx, 54f))
        addView(AppTheme.makeIconButton(ctx, IconType.BACK, "Back", onClick = onBack))
        addView(AppTheme.makeText(ctx, title, 20f, AppTheme.textPrimary, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = AppTheme.dp(ctx, 12f) }
        })
    }

    private fun makePrimaryButton(ctx: Context, title: String, subtitle: String, icon: IconType, onClick: () -> Unit): View {
        val blue = AppTheme.primary(PlayerColor.BLUE)
        val blueDark = AppTheme.dark(PlayerColor.BLUE)
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            minimumHeight = AppTheme.dp(ctx, 64f)
            setPadding(AppTheme.dp(ctx, 16f), AppTheme.dp(ctx, 12f), AppTheme.dp(ctx, 18f), AppTheme.dp(ctx, 12f))
            background = AppTheme.gradientButtonRipple(ctx, blue, blueDark, 18f, 0x44FFFFFF)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            addView(FrameLayout(ctx).apply {
                val sz = AppTheme.dp(ctx, 40f)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = AppTheme.dp(ctx, 14f) }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x28FFFFFF) }
                addView(IconView(ctx, icon, Color.WHITE).apply {
                    val isz = AppTheme.dp(ctx, 19f)
                    layoutParams = FrameLayout.LayoutParams(isz, isz, Gravity.CENTER)
                })
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                addView(AppTheme.makeText(ctx, title, 17f, Color.WHITE, bold = true))
                addView(AppTheme.makeText(ctx, subtitle, 12f, 0xDDFFFFFF.toInt()))
            })
        }
    }

    private fun makeCompactTile(ctx: Context, label: String, icon: IconType, onClick: () -> Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        background = AppTheme.glassRipple(ctx, 16f)
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        addView(IconView(ctx, icon, AppTheme.textSecondary).apply {
            val sz = AppTheme.dp(ctx, 18f)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = AppTheme.dp(ctx, 7f) }
        })
        addView(AppTheme.makeText(ctx, label, 14f, AppTheme.textPrimary, medium = true))
    }

    private fun overlayButton(ctx: Context, label: String, start: Int, end: Int, textColor: Int, onClick: () -> Unit): View = LinearLayout(ctx).apply {
        gravity = Gravity.CENTER
        minimumHeight = AppTheme.dp(ctx, 48f)
        background = AppTheme.gradientButtonRipple(ctx, start, end, 14f, AppTheme.glassStroke)
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, AppTheme.dp(ctx, 48f)).apply { bottomMargin = AppTheme.dp(ctx, 8f) }
        addView(AppTheme.makeText(ctx, label, 15f, textColor, bold = true))
    }

    private fun segmentedRow(ctx: Context, options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit): View {
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            background = AppTheme.glassCardBg(ctx, 14f)
            val pad = AppTheme.dp(ctx, 4f)
            setPadding(pad, pad, pad, pad)
        }
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            bar.addView(FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, AppTheme.dp(ctx, 48f), 1f)
                background = if (selected) {
                    AppTheme.glassRipple(ctx, 11f, AppTheme.primary(PlayerColor.BLUE), 0x44FFFFFF)
                } else {
                    AppTheme.glassRipple(ctx, 11f, Color.TRANSPARENT, Color.TRANSPARENT)
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { onSelect(idx) }
                addView(AppTheme.makeText(
                    ctx, label, 12.5f,
                    if (selected) Color.WHITE else AppTheme.textSecondary,
                    bold = selected, medium = !selected, center = true
                ).apply {
                    layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)
                })
            })
        }
        return bar
    }

    private fun toggleRow(ctx: Context, title: String, subtitle: String, checked: Boolean, onToggle: (Boolean) -> Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = AppTheme.dp(ctx, 58f)
        setPadding(AppTheme.dp(ctx, 2f), AppTheme.dp(ctx, 8f), AppTheme.dp(ctx, 2f), AppTheme.dp(ctx, 8f))
        isClickable = true
        isFocusable = true
        setOnClickListener { onToggle(!checked) }
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = AppTheme.dp(ctx, 12f) }
            addView(AppTheme.makeText(ctx, title, 14f, AppTheme.textPrimary, medium = true))
            addView(AppTheme.makeText(ctx, subtitle, 11.5f, AppTheme.textMuted))
        })
        val green = AppTheme.primary(PlayerColor.GREEN)
        addView(FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(AppTheme.dp(ctx, 48f), AppTheme.dp(ctx, 28f))
            background = GradientDrawable().apply {
                cornerRadius = AppTheme.dpF(ctx, 14f)
                setColor(if (checked) green else AppTheme.dividerColor)
                setStroke(AppTheme.dp(ctx, 1f), if (checked) green else AppTheme.glassStroke)
            }
            addView(View(ctx).apply {
                val ts = AppTheme.dp(ctx, 22f)
                layoutParams = FrameLayout.LayoutParams(ts, ts, if (checked) Gravity.END or Gravity.CENTER_VERTICAL else Gravity.START or Gravity.CENTER_VERTICAL).apply {
                    marginStart = AppTheme.dp(ctx, 3f)
                    marginEnd = AppTheme.dp(ctx, 3f)
                }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            })
        })
    }

    private fun sectionLabel(ctx: Context, text: String): View = AppTheme.makeText(ctx, text, 11f, AppTheme.textMuted, bold = true).apply {
        letterSpacing = 0.08f
        setPadding(AppTheme.dp(ctx, 4f), AppTheme.dp(ctx, 14f), AppTheme.dp(ctx, 4f), AppTheme.dp(ctx, 7f))
    }

    private fun textCard(ctx: Context, body: String): View = LinearLayout(ctx).apply {
        background = AppTheme.glassCardBg(ctx, 16f)
        setPadding(AppTheme.dp(ctx, 14f), AppTheme.dp(ctx, 12f), AppTheme.dp(ctx, 14f), AppTheme.dp(ctx, 12f))
        addView(AppTheme.makeText(ctx, body, 12.5f, AppTheme.textSecondary).apply { setLineSpacing(0f, 1.3f) })
    }

    private fun divider(ctx: Context): View = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, AppTheme.dp(ctx, 1f).coerceAtLeast(1))
        setBackgroundColor(AppTheme.dividerColor)
    }

    private fun colorDot(ctx: Context, color: Int, sizeDp: Float): View = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(AppTheme.dp(ctx, sizeDp), AppTheme.dp(ctx, sizeDp))
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setStroke(AppTheme.dp(ctx, 1.2f), Color.WHITE)
        }
    }
}
