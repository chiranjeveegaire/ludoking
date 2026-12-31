package com.cg.ludo

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.cg.ludo.engine.GameMode
import com.cg.ludo.engine.GamePhase
import com.cg.ludo.engine.GameSerializer
import com.cg.ludo.engine.GameSettings
import com.cg.ludo.engine.GameState
import com.cg.ludo.engine.GameVariant
import com.cg.ludo.engine.LudoAi
import com.cg.ludo.engine.LudoEngine
import com.cg.ludo.engine.Player
import com.cg.ludo.engine.PlayerColor
import com.cg.ludo.engine.PlayerSlotConfig
import com.cg.ludo.engine.PlayerType
import com.cg.ludo.ui.AppTheme
import com.cg.ludo.ui.CornerPodViews
import com.cg.ludo.ui.DiceView
import com.cg.ludo.ui.HomeBackdropView
import com.cg.ludo.ui.IconType
import com.cg.ludo.ui.LudoBoardView
import com.cg.ludo.ui.ScreenBuilders
import com.cg.ludo.ui.SoundFx

private enum class Screen { HOME, SETUP, GAME, SETTINGS, ABOUT }

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var backdropView: HomeBackdropView
    private lateinit var contentHost: FrameLayout
    private lateinit var overlayHost: FrameLayout

    private val handler = Handler(Looper.getMainLooper())
    private var backCallback: OnBackInvokedCallback? = null

    private var currentScreen = Screen.HOME
    private var returnFromSettings = Screen.HOME
    private var isPaused = false
    private var lastIsLandscape = false

    private var settings = GameSettings()
    private var savedGame: GameState? = null

    private var draftMode = GameMode.PVC
    private var draftVariant = GameVariant.CLASSIC
    private var draftCount = 4
    private var draftConfigs = LudoEngine.defaultConfigs(GameMode.PVC, 4)

    private var gameState: GameState? = null
    private var isRolling = false
    private var isAnimatingMove = false
    private var isBoardTilted3D = false

    // Game view refs
    private var boardView: LudoBoardView? = null
    private var diceView: DiceView? = null
    private var diceLayer: FrameLayout? = null
    private var diceTraySizePx: Int = 0
    private var turnDotView: View? = null
    private var turnTitleView: TextView? = null
    private var statusHintView: TextView? = null
    private var autoPlayChip: TextView? = null
    private var sixPipsRow: LinearLayout? = null
    private var badgesPrimaryRow: LinearLayout? = null
    private var badgesSecondaryRow: LinearLayout? = null
    private val cornerPods = mutableMapOf<PlayerColor, CornerPodViews>()
    private var turnTimerAnimator: ValueAnimator? = null
    private var toastBanner: TextView? = null
    private var toastHideRunnable: Runnable? = null

    companion object {
        private const val PREFS = "ludo_prefs"
        private const val KEY_SETTINGS = "s1"
        private const val KEY_GAME = "g1"
        private const val TURN_TIMER_MS = 12_000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        settings = try {
            GameSerializer.decodeSettings(prefs.getString(KEY_SETTINGS, null))
        } catch (_: Exception) {
            GameSettings()
        }
        savedGame = try {
            GameSerializer.decodeGame(prefs.getString(KEY_GAME, null))
        } catch (_: Exception) {
            null
        }
        AppTheme.mode = settings.themeMode
        SoundFx.enabled = settings.soundEnabled

        val root = FrameLayout(this)
        backdropView = HomeBackdropView(this)
        contentHost = FrameLayout(this)
        overlayHost = FrameLayout(this)
        root.addView(backdropView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(contentHost, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(overlayHost, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        applySafeInsets(contentHost)
        applySafeInsets(overlayHost)
        setContentView(root)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { window.setDecorFitsSystemWindows(false) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                window.decorView.systemUiVisibility =
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            }
        }
        applyThemeMode()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val cb = OnBackInvokedCallback { handleBack() }
                backCallback = cb
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb)
            }
        }

        lastIsLandscape = isLandscapeDisplay()
        showScreen(Screen.HOME)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (isFinishing || isDestroyed) return
        val nowLand = isLandscapeDisplay()
        if (nowLand != lastIsLandscape || currentScreen == Screen.HOME || currentScreen == Screen.SETUP) {
            lastIsLandscape = nowLand
            val preservePause = isPaused
            diceView?.resetCustomPosition()
            showScreen(currentScreen)
            if (preservePause && currentScreen == Screen.GAME) openPause()
        } else {
            diceView?.post { diceView?.clampToParent() }
        }
    }

    private fun isLandscapeDisplay(): Boolean {
        val dm = resources.displayMetrics
        return dm.widthPixels > dm.heightPixels * 1.12f
    }

    private fun applyThemeMode() {
        AppTheme.mode = settings.themeMode
        if (::backdropView.isInitialized) backdropView.refreshTheme()
        val lightBars = AppTheme.isLightSurface
        val decor = window?.peekDecorView() ?: return
        decor.post {
            if (isFinishing || isDestroyed) return@post
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    window.insetsController?.setSystemBarsAppearance(
                        if (lightBars) WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS else 0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    )
                } else {
                    @Suppress("DEPRECATION")
                    var flags = decor.systemUiVisibility
                    flags = if (lightBars) {
                        flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    } else {
                        flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
                    }
                    @Suppress("DEPRECATION")
                    decor.systemUiVisibility = flags
                }
            }
        }
    }

    private fun cycleTheme() {
        settings = settings.copy(themeMode = settings.themeMode.next())
        persistSettings()
        applyThemeMode()
        gameState = gameState?.copy(settings = settings)
        val wasPaused = isPaused
        showScreen(currentScreen)
        if (wasPaused && currentScreen == Screen.GAME) openPause()
    }

    private fun applySafeInsets(target: View) {
        target.setOnApplyWindowInsetsListener { v, insets ->
            val l: Int; val t: Int; val r: Int; val b: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sys = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                l = sys.left; t = sys.top; r = sys.right; b = sys.bottom
            } else {
                @Suppress("DEPRECATION")
                l = insets.systemWindowInsetLeft
                @Suppress("DEPRECATION")
                t = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                r = insets.systemWindowInsetRight
                @Suppress("DEPRECATION")
                b = insets.systemWindowInsetBottom
            }
            v.setPadding(l, t, r, b)
            diceView?.post { diceView?.clampToParent() }
            insets
        }
    }

    @Deprecated("Handled via OnBackInvokedCallback on Android 13+")
    override fun onBackPressed() { handleBack() }

    private fun handleBack() {
        when {
            isPaused -> closePause()
            currentScreen == Screen.GAME && gameState?.isGameOver == true -> {
                clearPendingTasks()
                showScreen(Screen.HOME)
            }
            currentScreen == Screen.GAME -> openPause()
            currentScreen == Screen.SETTINGS -> {
                if (returnFromSettings == Screen.GAME && gameState != null) {
                    gameState = gameState?.copy(settings = settings)
                    showScreen(Screen.GAME)
                } else showScreen(Screen.HOME)
            }
            currentScreen == Screen.SETUP || currentScreen == Screen.ABOUT -> showScreen(Screen.HOME)
            else -> finish()
        }
    }

    override fun onPause() {
        super.onPause()
        persistGameIfActive()
    }

    override fun onDestroy() {
        clearPendingTasks()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backCallback?.let { cb ->
                runCatching { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb) }
            }
            backCallback = null
        }
        super.onDestroy()
    }

    private fun toggleSound() {
        settings = settings.copy(soundEnabled = !settings.soundEnabled)
        SoundFx.enabled = settings.soundEnabled
        persistSettings()
        gameState = gameState?.copy(settings = settings)
        val wasPaused = isPaused
        showScreen(currentScreen)
        if (wasPaused && currentScreen == Screen.GAME) openPause()
    }

    private fun toggle3DTilt() {
        isBoardTilted3D = !isBoardTilted3D
        boardView?.setCamera3DTilt(isBoardTilted3D, animate = true)
        showToast(if (isBoardTilted3D) "3D Perspective View" else "Top-Down View")
    }

    private fun toggleAutoPlay() {
        settings = settings.copy(turnTimerEnabled = !settings.turnTimerEnabled)
        persistSettings()
        gameState = gameState?.copy(settings = settings)
        refreshGameUi()
        showToast(if (settings.turnTimerEnabled) "Auto-Play Timer: ON" else "Auto-Play Timer: OFF")
    }

    private fun clearPendingTasks() {
        handler.removeCallbacksAndMessages(null)
        stopTurnTimer()
        isRolling = false
        isAnimatingMove = false
        boardView?.clearAnimations()
    }

    private fun persistSettings() {
        SoundFx.enabled = settings.soundEnabled
        prefs.edit().putString(KEY_SETTINGS, GameSerializer.encodeSettings(settings)).apply()
    }

    private fun persistGameIfActive() {
        val gs = gameState
        if (gs != null && !gs.isGameOver) {
            savedGame = gs
            prefs.edit().putString(KEY_GAME, GameSerializer.encodeGame(gs)).apply()
        }
    }

    private fun clearSavedGame() {
        savedGame = null
        prefs.edit().remove(KEY_GAME).apply()
    }

    private fun showScreen(screen: Screen) {
        if (isFinishing || isDestroyed) return
        currentScreen = screen
        isPaused = false
        clearPendingTasks()
        overlayHost.removeAllViews()
        contentHost.removeAllViews()

        val view = when (screen) {
            Screen.HOME -> {
                clearPendingTasks()
                ScreenBuilders.buildHomeScreen(
                    this,
                    savedGame = savedGame,
                    themeMode = settings.themeMode,
                    variant = draftVariant,
                    onCycleTheme = { cycleTheme() },
                    onVariantChange = {
                        if (it != draftVariant) {
                            draftVariant = it
                            showScreen(Screen.HOME)
                        }
                    },
                    onResume = {
                        val gs = savedGame
                        if (gs != null) {
                            gameState = gs.copy(settings = settings)
                            diceView?.resetCustomPosition()
                            showScreen(Screen.GAME)
                        } else openSetup(draftMode)
                    },
                    onPlay = { openSetup(draftMode) },
                    onPvP = { openSetup(GameMode.PVP) },
                    onPvC = { openSetup(GameMode.PVC) },
                    onSettings = { returnFromSettings = Screen.HOME; showScreen(Screen.SETTINGS) },
                    onAbout = { showScreen(Screen.ABOUT) }
                )
            }
            Screen.SETUP -> ScreenBuilders.buildSetupScreen(
                this,
                mode = draftMode,
                variant = draftVariant,
                playerCount = draftCount,
                configs = draftConfigs,
                difficulty = settings.difficulty,
                onBack = { showScreen(Screen.HOME) },
                onModeChange = {
                    if (it != draftMode) {
                        draftMode = it
                        draftConfigs = LudoEngine.defaultConfigs(draftMode, draftCount)
                        showScreen(Screen.SETUP)
                    }
                },
                onVariantChange = {
                    if (it != draftVariant) {
                        draftVariant = it
                        showScreen(Screen.SETUP)
                    }
                },
                onCountChange = {
                    if (it != draftCount) {
                        draftCount = it
                        draftConfigs = LudoEngine.defaultConfigs(draftMode, draftCount)
                        showScreen(Screen.SETUP)
                    }
                },
                onCycleColor = { cycleColor(it) },
                onToggleType = { toggleType(it) },
                onRename = { renamePlayer(it) },
                onDifficultyChange = {
                    settings = settings.copy(difficulty = it)
                    persistSettings()
                    showScreen(Screen.SETUP)
                },
                onStart = { startNewGame() }
            )
            Screen.GAME -> buildGameScreen()
            Screen.SETTINGS -> ScreenBuilders.buildSettingsScreen(
                this,
                settings = settings,
                onBack = {
                    if (returnFromSettings == Screen.GAME && gameState != null) {
                        gameState = gameState?.copy(settings = settings)
                        persistGameIfActive()
                        showScreen(Screen.GAME)
                    } else showScreen(Screen.HOME)
                },
                onUpdate = { updated ->
                    settings = updated
                    persistSettings()
                    applyThemeMode()
                    gameState = gameState?.copy(settings = settings)
                    showScreen(Screen.SETTINGS)
                }
            )
            Screen.ABOUT -> ScreenBuilders.buildAboutScreen(this) { showScreen(Screen.HOME) }
        }

        contentHost.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        if (screen == Screen.GAME) {
            refreshGameUi()
            maybeScheduleBotTurn()
        }
    }

    private fun openSetup(mode: GameMode) {
        draftMode = mode
        draftConfigs = LudoEngine.defaultConfigs(mode, draftCount)
        showScreen(Screen.SETUP)
    }

    private fun cycleColor(idx: Int) {
        if (idx !in draftConfigs.indices) return
        val current = draftConfigs[idx].color
        val all = PlayerColor.entries
        val next = all[(current.ordinal + 1) % all.size]
        val swap = draftConfigs.indexOfFirst { it.color == next }
        val m = draftConfigs.toMutableList()
        if (swap >= 0 && swap != idx) m[swap] = m[swap].copy(color = current)
        m[idx] = m[idx].copy(color = next)
        draftConfigs = m
        showScreen(Screen.SETUP)
    }

    private fun toggleType(idx: Int) {
        if (idx !in draftConfigs.indices) return
        val m = draftConfigs.toMutableList()
        val old = m[idx]
        val nextType = if (old.type == PlayerType.HUMAN) PlayerType.BOT else PlayerType.HUMAN
        val nextName = when {
            nextType == PlayerType.BOT && old.name.startsWith("Player ") -> "Bot ${idx + 1}"
            nextType == PlayerType.HUMAN && old.name.startsWith("Bot ") -> "Player ${idx + 1}"
            else -> old.name
        }
        m[idx] = old.copy(type = nextType, name = nextName)
        draftConfigs = m
        showScreen(Screen.SETUP)
    }

    private fun renamePlayer(idx: Int) {
        if (isFinishing || isDestroyed || idx !in draftConfigs.indices) return
        val input = EditText(this).apply {
            setText(draftConfigs[idx].name)
            setSelection(text.length)
            isSingleLine = true
            filters = arrayOf(InputFilter.LengthFilter(14))
        }
        AlertDialog.Builder(this, if (AppTheme.isLightSurface) android.R.style.Theme_Material_Light_Dialog_Alert else android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Player Name")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                if (idx !in draftConfigs.indices) return@setPositiveButton
                val cleaned = input.text.toString().trim().ifEmpty { draftConfigs[idx].color.label }
                val m = draftConfigs.toMutableList()
                m[idx] = m[idx].copy(name = cleaned)
                draftConfigs = m
                showScreen(Screen.SETUP)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startNewGame() {
        clearPendingTasks()
        diceView?.resetCustomPosition()
        gameState = LudoEngine.createGame(draftMode, draftConfigs, settings, draftVariant)
        persistGameIfActive()
        showScreen(Screen.GAME)
    }

    private fun restartGame() {
        val gs = gameState ?: return
        clearPendingTasks()
        diceView?.resetCustomPosition()
        val cfgs = gs.players.map { PlayerSlotConfig(it.color, it.name, it.type) }
        gameState = LudoEngine.createGame(gs.mode, cfgs, settings, gs.variant)
        isPaused = false
        overlayHost.removeAllViews()
        persistGameIfActive()
        refreshGameUi()
        maybeScheduleBotTurn()
    }

    private fun confirmRestart() {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this, if (AppTheme.isLightSurface) android.R.style.Theme_Material_Light_Dialog_Alert else android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Restart?")
            .setMessage("Reset all tokens back to start.")
            .setPositiveButton("Restart") { _, _ -> restartGame() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openPause() {
        if (isPaused || currentScreen != Screen.GAME) return
        isPaused = true
        stopTurnTimer()
        handler.removeCallbacksAndMessages(null)
        overlayHost.removeAllViews()
        overlayHost.addView(
            ScreenBuilders.buildPauseOverlay(
                this,
                themeMode = settings.themeMode,
                isTilted3D = isBoardTilted3D,
                onResume = { closePause() },
                onRestart = { restartGame() },
                onToggleTilt = { isBoardTilted3D = !isBoardTilted3D; closePause(); boardView?.setCamera3DTilt(isBoardTilted3D, animate = true) },
                onCycleTheme = { cycleTheme() },
                onSettings = { isPaused = false; returnFromSettings = Screen.GAME; showScreen(Screen.SETTINGS) },
                onMainMenu = { persistGameIfActive(); clearPendingTasks(); showScreen(Screen.HOME) }
            )
        )
    }

    private fun closePause() {
        isPaused = false
        overlayHost.removeAllViews()
        refreshGameUi()
        maybeScheduleBotTurn()
    }

    /**
     * Responsive game screen with Ludo King corner player pods, corner-gliding 3D dice trays,
     * and full-screen free-drag & flick-throw physics.
     */
    private fun buildGameScreen(): View {
        val isLand = isLandscapeDisplay()
        val dm = resources.displayMetrics
        val minDp = minOf(dm.widthPixels, dm.heightPixels) / dm.density
        val dieSizeDp = (minDp * 0.175f).coerceIn(58f, 84f)
        val trayPx = AppTheme.dp(this, dieSizeDp)
        diceTraySizePx = trayPx

        val outerFrame = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        }

        // Top utility bar (Menu, Active Turn pill, Sound toggle, Theme toggle, Restart, Pause)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, AppTheme.dp(this@MainActivity, 50f))
        }
        topBar.addView(AppTheme.makeIconButton(this, IconType.BACK, "Menu") { openPause() })
        val turnPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = AppTheme.glassCardBg(this@MainActivity, 999f)
            setPadding(AppTheme.dp(this@MainActivity, 10f), 0, AppTheme.dp(this@MainActivity, 10f), 0)
            layoutParams = LinearLayout.LayoutParams(0, AppTheme.dp(this@MainActivity, 38f), 1f).apply {
                marginStart = AppTheme.dp(this@MainActivity, 5f)
                marginEnd = AppTheme.dp(this@MainActivity, 5f)
            }
            turnDotView = View(this@MainActivity).apply {
                val ds = AppTheme.dp(this@MainActivity, 11f)
                layoutParams = LinearLayout.LayoutParams(ds, ds).apply { marginEnd = AppTheme.dp(this@MainActivity, 6f) }
            }
            turnTitleView = AppTheme.makeText(this@MainActivity, "", 13f, AppTheme.textPrimary, bold = true).apply { maxLines = 1 }
            addView(turnDotView)
            addView(turnTitleView)
        }
        topBar.addView(turnPill)
        topBar.addView(
            AppTheme.makeIconButton(
                this,
                IconType.VIEW_3D,
                "Toggle 3D Perspective View"
            ) { toggle3DTilt() }.apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = AppTheme.dp(this@MainActivity, 4f)
            }
        )
        topBar.addView(
            AppTheme.makeIconButton(
                this,
                if (settings.soundEnabled) IconType.SOUND_ON else IconType.SOUND_OFF,
                if (settings.soundEnabled) "Mute sound" else "Unmute sound"
            ) { toggleSound() }.apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = AppTheme.dp(this@MainActivity, 4f)
            }
        )
        topBar.addView(AppTheme.makeIconButton(this, ScreenBuilders.themeIcon(settings.themeMode), "Switch theme") { cycleTheme() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = AppTheme.dp(this@MainActivity, 4f)
        })
        topBar.addView(AppTheme.makeIconButton(this, IconType.RESTART, "Restart") { confirmRestart() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = AppTheme.dp(this@MainActivity, 4f)
        })
        topBar.addView(AppTheme.makeIconButton(this, IconType.PAUSE, "Pause") { openPause() })

        // Board & floating toast banner
        val boardContainer = FrameLayout(this)
        val bv = LudoBoardView(this).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER)
            setCamera3DTilt(isBoardTilted3D, animate = false)
            onTokenTap = { handleHumanTokenTap(it) }
            onStepHop = { SoundFx.playTokenHop() }
        }
        boardView = bv
        boardContainer.addView(bv)

        val banner = AppTheme.makeText(this, "", 13f, Color.WHITE, bold = true, center = true).apply {
            background = AppTheme.pillBadge(this@MainActivity, 0xE60F172A.toInt(), 0x55FFFFFF, 999f)
            setPadding(AppTheme.dp(this@MainActivity, 16f), AppTheme.dp(this@MainActivity, 8f), AppTheme.dp(this@MainActivity, 16f), AppTheme.dp(this@MainActivity, 8f))
            alpha = 0f
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)
        }
        toastBanner = banner
        boardContainer.addView(banner)

        badgesPrimaryRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        badgesSecondaryRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        // Compact status, Auto-Play toggle & sixes bar (tapping bar re-docks free-floating dice)
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = AppTheme.glassCardBg(this@MainActivity, 14f)
            setPadding(AppTheme.dp(this@MainActivity, 10f), 0, AppTheme.dp(this@MainActivity, 6f), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                diceView?.resetCustomPosition()
                dockDiceToActiveCorner(animate = true)
            }
            statusHintView = AppTheme.makeText(this@MainActivity, "Tap or flick dice", 13f, AppTheme.textPrimary, bold = true).apply {
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            }
            sixPipsRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, AppTheme.dp(this@MainActivity, 6f), 0)
            }
            val autoChip = AppTheme.makeText(this@MainActivity, "Auto", 11.5f, Color.WHITE, bold = true, center = true).apply {
                minimumWidth = AppTheme.dp(this@MainActivity, 52f)
                minimumHeight = AppTheme.dp(this@MainActivity, 48f)
                setPadding(AppTheme.dp(this@MainActivity, 10f), 0, AppTheme.dp(this@MainActivity, 10f), 0)
                isClickable = true
                isFocusable = true
                contentDescription = "Toggle Auto-Play Timer"
                setOnClickListener { toggleAutoPlay() }
            }
            autoPlayChip = autoChip
            addView(statusHintView)
            addView(sixPipsRow)
            addView(autoChip)
        }

        if (isLand) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                setPadding(AppTheme.dp(this@MainActivity, 8f), AppTheme.dp(this@MainActivity, 6f), AppTheme.dp(this@MainActivity, 8f), AppTheme.dp(this@MainActivity, 6f))
            }
            boardContainer.layoutParams = LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply {
                marginEnd = AppTheme.dp(this@MainActivity, 10f)
            }
            row.addView(boardContainer)

            val rail = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val railW = (dm.widthPixels * 0.40f).toInt().coerceIn(AppTheme.dp(this@MainActivity, 250f), AppTheme.dp(this@MainActivity, 380f))
                layoutParams = LinearLayout.LayoutParams(railW, MATCH_PARENT)
            }
            rail.addView(topBar)
            rail.addView(badgesPrimaryRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = AppTheme.dp(this@MainActivity, 10f) })
            rail.addView(badgesSecondaryRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = AppTheme.dp(this@MainActivity, 8f) })
            rail.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
            rail.addView(statusCard, LinearLayout.LayoutParams(MATCH_PARENT, AppTheme.dp(this@MainActivity, 48f)))
            row.addView(rail)
            outerFrame.addView(row)
        } else {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                setPadding(AppTheme.dp(this@MainActivity, 8f), AppTheme.dp(this@MainActivity, 4f), AppTheme.dp(this@MainActivity, 8f), AppTheme.dp(this@MainActivity, 8f))
            }
            col.addView(topBar)
            col.addView(badgesPrimaryRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                topMargin = AppTheme.dp(this@MainActivity, 6f)
                bottomMargin = AppTheme.dp(this@MainActivity, 4f)
            })
            boardContainer.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
            col.addView(boardContainer)
            col.addView(badgesSecondaryRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                topMargin = AppTheme.dp(this@MainActivity, 4f)
                bottomMargin = AppTheme.dp(this@MainActivity, 6f)
            })
            col.addView(statusCard, LinearLayout.LayoutParams(MATCH_PARENT, AppTheme.dp(this@MainActivity, 48f)))
            outerFrame.addView(col)
        }

        // Free-floating 3D Dice overlay: auto-glides between corner pods or drags anywhere!
        val layer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            clipChildren = false
            clipToPadding = false
        }
        val dv = DiceView(this).apply {
            layoutParams = FrameLayout.LayoutParams(trayPx, trayPx)
            onRollTap = { handleHumanRollTap() }
        }
        diceView = dv
        diceLayer = layer
        layer.addView(dv)
        outerFrame.addView(layer)

        layer.post {
            if (layer.isAttachedToWindow && dv.isAttachedToWindow) {
                dockDiceToActiveCorner(animate = false)
            }
        }
        layer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (layer.isAttachedToWindow && dv.isAttachedToWindow) {
                if (dv.isDocked) dockDiceToActiveCorner(animate = false) else dv.clampToParent()
            }
        }

        return outerFrame
    }

    private fun dockDiceToActiveCorner(animate: Boolean) {
        val gs = gameState ?: return
        val dv = diceView ?: return
        val layer = diceLayer ?: return
        if (!layer.isAttachedToWindow || !dv.isAttachedToWindow) return
        if (!dv.isDocked) {
            dv.clampToParent()
            return
        }
        val activeColor = gs.currentPlayer.color
        val tray = cornerPods[activeColor]?.diceTray
        if (tray == null || !tray.isAttachedToWindow || tray.width <= 0 || tray.height <= 0) {
            dv.placeDefaultPosition(layer.width, layer.height, isLandscapeDisplay())
            return
        }
        val layerLoc = IntArray(2)
        val trayLoc = IntArray(2)
        layer.getLocationInWindow(layerLoc)
        tray.getLocationInWindow(trayLoc)
        val targetX = (trayLoc[0] - layerLoc[0]) + (tray.width - dv.width) * 0.5f
        val targetY = (trayLoc[1] - layerLoc[1]) + (tray.height - dv.height) * 0.5f
        dv.dockTo(targetX, targetY, animate)
    }

    private fun refreshGameUi() {
        val gs = gameState ?: return
        val current = gs.currentPlayer
        val curCol = AppTheme.primary(current.color)
        val isHumanTurn = current.type == PlayerType.HUMAN && !gs.isGameOver && !isPaused

        turnDotView?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(curCol)
            setStroke(AppTheme.dp(this@MainActivity, 1.5f), Color.WHITE)
        }
        turnTitleView?.text = if (gs.isGameOver) "Game Over" else {
            val tag = if (current.type == PlayerType.BOT) " • Bot" else ""
            "${current.name}$tag"
        }

        statusHintView?.text = when {
            gs.isGameOver -> gs.statusMessage
            isRolling -> "Rolling..."
            isAnimatingMove -> "Moving..."
            current.type == PlayerType.BOT && gs.phase == GamePhase.WAIT_ROLL -> "${current.name} rolling..."
            current.type == PlayerType.BOT -> "${current.name} thinking..."
            gs.phase == GamePhase.WAIT_ROLL -> "Tap or flick dice"
            else -> "Tap a glowing pawn"
        }

        autoPlayChip?.let { chip ->
            val on = gs.settings.turnTimerEnabled
            val green = AppTheme.primary(PlayerColor.GREEN)
            chip.text = if (on) "Auto ON" else "Auto OFF"
            chip.setTextColor(if (on) Color.WHITE else AppTheme.textSecondary)
            chip.background = AppTheme.pillBadge(
                this,
                fill = if (on) AppTheme.withAlpha(green, 215) else AppTheme.glassFillStrong,
                stroke = if (on) green else AppTheme.glassStroke,
                radiusDp = 10f
            )
        }

        sixPipsRow?.let { row ->
            row.removeAllViews()
            if (gs.settings.threeSixesPenalty && gs.consecutiveSixes > 0) {
                row.addView(AppTheme.makeText(this, "6s ", 11f, AppTheme.textMuted, medium = true))
                repeat(3) { i ->
                    row.addView(View(this).apply {
                        val s = AppTheme.dp(this@MainActivity, 8f)
                        layoutParams = LinearLayout.LayoutParams(s, s).apply { marginStart = AppTheme.dp(this@MainActivity, 4f) }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(if (i < gs.consecutiveSixes) AppTheme.accentGold else AppTheme.dividerColor)
                        }
                    })
                }
            } else {
                val dockLabel = if (diceView?.isDocked == false) "Dock" else "${gs.variant.label} • ${gs.players.size}P"
                row.addView(AppTheme.makeText(this, dockLabel, 11f, AppTheme.textMuted))
            }
        }

        cornerPods.clear()
        val byColor = gs.players.associateBy { it.color }
        populateCornerRow(badgesPrimaryRow, PlayerColor.RED, byColor[PlayerColor.RED], PlayerColor.GREEN, byColor[PlayerColor.GREEN], gs)
        populateCornerRow(badgesSecondaryRow, PlayerColor.BLUE, byColor[PlayerColor.BLUE], PlayerColor.YELLOW, byColor[PlayerColor.YELLOW], gs)

        val legalMoves = if (gs.phase == GamePhase.WAIT_MOVE) LudoEngine.getLegalMoves(gs) else emptyList()
        val canMove = isHumanTurn && gs.phase == GamePhase.WAIT_MOVE && !isRolling && !isAnimatingMove
        boardView?.setGameState(gs, legalMoves, canMove, settings.hapticsEnabled)

        val canRoll = isHumanTurn && gs.phase == GamePhase.WAIT_ROLL && !isRolling && !isAnimatingMove
        diceView?.updateState(gs.diceValue, curCol, canRoll, settings.hapticsEnabled)
        diceLayer?.post { dockDiceToActiveCorner(animate = true) }

        if (isHumanTurn && !isRolling && !isAnimatingMove && gs.settings.turnTimerEnabled) {
            startTurnTimer(gs)
        } else {
            stopTurnTimer()
        }

        if (gs.isGameOver && overlayHost.childCount == 0) {
            clearSavedGame()
            SoundFx.playWinFanfare()
            boardView?.triggerWinnerConfetti()
            handler.postDelayed({
                val st = gameState ?: return@postDelayed
                if (!isFinishing && !isDestroyed && currentScreen == Screen.GAME && st.isGameOver && overlayHost.childCount == 0) {
                    overlayHost.addView(
                        ScreenBuilders.buildWinnerOverlay(
                            this, st,
                            onPlayAgain = { restartGame() },
                            onMainMenu = { clearPendingTasks(); showScreen(Screen.HOME) }
                        )
                    )
                }
            }, 600L)
        }
    }

    private fun populateCornerRow(
        row: LinearLayout?,
        leftColor: PlayerColor,
        leftPlayer: Player?,
        rightColor: PlayerColor,
        rightPlayer: Player?,
        gs: GameState
    ) {
        row ?: return
        row.removeAllViews()
        val trayPx = diceTraySizePx.coerceAtLeast(AppTheme.dp(this, 56f))

        fun addCorner(color: PlayerColor, player: Player?, traySideRight: Boolean, addEndMargin: Boolean) {
            val rankIdx = if (player != null) gs.finishOrder.indexOf(color) else -1
            val isCurrent = player != null && !gs.isGameOver && gs.currentPlayer.color == color
            val pod = ScreenBuilders.buildCornerPod(
                this,
                player = player,
                color = color,
                traySideRight = traySideRight,
                traySizePx = trayPx,
                isCurrent = isCurrent,
                rank = if (rankIdx >= 0) rankIdx + 1 else null,
                tokensToWin = gs.tokensToWin,
                onTrayTap = {
                    diceView?.resetCustomPosition()
                    dockDiceToActiveCorner(animate = true)
                }
            )
            pod.root.layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                if (addEndMargin) marginEnd = AppTheme.dp(this@MainActivity, 5f)
                else marginStart = AppTheme.dp(this@MainActivity, 5f)
            }
            cornerPods[color] = pod
            row.addView(pod.root)
        }

        addCorner(leftColor, leftPlayer, traySideRight = true, addEndMargin = true)
        addCorner(rightColor, rightPlayer, traySideRight = false, addEndMargin = false)
    }

    private fun startTurnTimer(gs: GameState) {
        stopTurnTimer()
        val bar = cornerPods[gs.currentPlayer.color]?.timerBar ?: return
        bar.visibility = View.VISIBLE
        bar.pivotX = 0f
        bar.scaleX = 1f
        val snapshot = gs
        turnTimerAnimator = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = TURN_TIMER_MS
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                bar.scaleX = va.animatedValue as Float
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled || isFinishing || isDestroyed || isPaused || currentScreen != Screen.GAME) return
                    val latest = gameState ?: return
                    if (latest !== snapshot || isRolling || isAnimatingMove || latest.isGameOver) return
                    if (latest.phase == GamePhase.WAIT_ROLL) {
                        performRoll()
                    } else if (latest.phase == GamePhase.WAIT_MOVE) {
                        LudoAi.chooseMove(latest, LudoEngine.getLegalMoves(latest))?.let { performMove(it.tokenId) }
                    }
                }
            })
            start()
        }
    }

    private fun stopTurnTimer() {
        turnTimerAnimator?.cancel()
        turnTimerAnimator = null
        for (pod in cornerPods.values) {
            pod.timerBar.visibility = View.GONE
            pod.timerBar.scaleX = 1f
        }
    }

    private fun handleHumanRollTap() {
        val gs = gameState ?: return
        if (isPaused || isRolling || isAnimatingMove || gs.isGameOver) return
        if (gs.phase != GamePhase.WAIT_ROLL || gs.currentPlayer.type != PlayerType.HUMAN) return
        performRoll()
    }

    private fun handleHumanTokenTap(tokenId: Int) {
        val gs = gameState ?: return
        if (isPaused || isRolling || isAnimatingMove || gs.isGameOver) return
        if (gs.phase != GamePhase.WAIT_MOVE || gs.currentPlayer.type != PlayerType.HUMAN) return
        performMove(tokenId)
    }

    private fun performRoll() {
        val gs = gameState ?: return
        if (gs.phase != GamePhase.WAIT_ROLL || isRolling || isAnimatingMove) return
        stopTurnTimer()
        val result = LudoEngine.rollDice(gs)
        isRolling = true
        SoundFx.playDiceRoll()
        refreshGameUi()

        diceView?.animateRollTo(result.value, settings.fastAnimations) {
            if (isFinishing || isDestroyed) return@animateRollTo
            isRolling = false
            gameState = result.nextState
            persistGameIfActive()

            if (result.forfeitedThreeSixes) {
                showToast("3 sixes! Turn skipped")
                refreshGameUi()
                maybeScheduleBotTurn()
                return@animateRollTo
            }
            if (result.value == 6) {
                SoundFx.playSixBonus()
            }
            if (result.noValidMoves) {
                val allLocked = gs.currentPlayer.tokens.all { it.isLocked }
                showToast(if (allLocked && result.value != 6) "Rolled ${result.value} — Need 6 to unlock" else "Rolled ${result.value} — No moves")
                refreshGameUi()
                maybeScheduleBotTurn()
                return@animateRollTo
            }

            refreshGameUi()
            val cur = result.nextState.currentPlayer
            if (cur.type == PlayerType.BOT) {
                handler.postDelayed({
                    val latest = gameState ?: return@postDelayed
                    if (!isFinishing && !isDestroyed && !isPaused && currentScreen == Screen.GAME && latest === result.nextState && latest.phase == GamePhase.WAIT_MOVE) {
                        LudoAi.chooseMove(latest, result.legalMoves)?.let { performMove(it.tokenId) }
                    }
                }, if (settings.fastAnimations) 240L else 480L)
            } else if (result.legalMoves.size == 1) {
                val only = result.legalMoves.first()
                handler.postDelayed({
                    val latest = gameState ?: return@postDelayed
                    if (!isFinishing && !isDestroyed && !isPaused && currentScreen == Screen.GAME && latest === result.nextState && latest.phase == GamePhase.WAIT_MOVE && !isAnimatingMove && !isRolling) {
                        performMove(only.tokenId)
                    }
                }, if (settings.fastAnimations) 140L else 240L)
            }
        }
    }

    private fun performMove(tokenId: Int) {
        val gs = gameState ?: return
        if (gs.phase != GamePhase.WAIT_MOVE || isAnimatingMove) return
        stopTurnTimer()
        val tokenBefore = gs.currentPlayer.tokens.firstOrNull { it.id == tokenId } ?: return
        val fromStep = tokenBefore.step
        val result = LudoEngine.applyMove(gs, tokenId) ?: return

        isAnimatingMove = true
        if (result.captured.isNotEmpty()) {
            handler.postDelayed({ SoundFx.playCapture() }, if (settings.fastAnimations) 120L else 220L)
        }
        boardView?.animateMoveSequence(
            movedToken = tokenBefore,
            fromStep = fromStep,
            stepPath = result.pathCoords,
            captured = result.captured,
            reachedHome = result.reachedHome,
            fast = settings.fastAnimations
        ) {
            if (isFinishing || isDestroyed) return@animateMoveSequence
            isAnimatingMove = false
            gameState = result.nextState
            persistGameIfActive()
            if (result.reachedHome && !result.nextState.isGameOver) {
                SoundFx.playHomeReach()
            }
            if (result.message.isNotEmpty() && (result.captured.isNotEmpty() || result.reachedHome || result.playerFinishedRank != null)) {
                showToast(result.message)
            }
            refreshGameUi()
            maybeScheduleBotTurn()
        }
    }

    private fun maybeScheduleBotTurn() {
        val gs = gameState ?: return
        if (isPaused || currentScreen != Screen.GAME || gs.isGameOver || isRolling || isAnimatingMove) return
        if (gs.currentPlayer.type != PlayerType.BOT) return

        handler.postDelayed({
            val latest = gameState ?: return@postDelayed
            if (isPaused || currentScreen != Screen.GAME || latest.isGameOver || isRolling || isAnimatingMove) return@postDelayed
            if (latest.currentPlayer.type != PlayerType.BOT) return@postDelayed
            if (latest.phase == GamePhase.WAIT_ROLL) {
                performRoll()
            } else {
                LudoAi.chooseMove(latest, LudoEngine.getLegalMoves(latest))?.let { performMove(it.tokenId) }
            }
        }, if (settings.fastAnimations) 260L else 520L)
    }

    private fun showToast(text: String) {
        val banner = toastBanner ?: return
        toastHideRunnable?.let { handler.removeCallbacks(it) }
        banner.animate().cancel()
        banner.text = text
        banner.visibility = View.VISIBLE
        banner.alpha = 0f
        banner.scaleX = 0.9f
        banner.scaleY = 0.9f
        banner.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150L).start()
        val hide = Runnable {
            if (!banner.isAttachedToWindow) return@Runnable
            banner.animate().alpha(0f).scaleX(0.95f).scaleY(0.95f).setDuration(190L)
                .withEndAction {
                    if (banner.isAttachedToWindow) banner.visibility = View.GONE
                }.start()
        }
        toastHideRunnable = hide
        handler.postDelayed(hide, 1350L)
    }
}
