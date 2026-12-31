package com.cg.ludo.engine

enum class PlayerColor(val label: String, val sortOrder: Int) {
    BLUE("Blue", 0),
    RED("Red", 1),
    GREEN("Green", 2),
    YELLOW("Yellow", 3);

    companion object {
        fun fromName(name: String): PlayerColor =
            entries.firstOrNull { it.name == name } ?: BLUE
    }
}

enum class PlayerType { HUMAN, BOT }

enum class Difficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun fromName(name: String): Difficulty =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

enum class GameMode { PVP, PVC }

enum class GameVariant(val label: String) {
    CLASSIC("Classic"),
    QUICK("Quick")
}

enum class GamePhase {
    WAIT_ROLL,
    WAIT_MOVE,
    GAME_OVER
}

enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    EYE_SAFETY("Eye Safety");

    fun next(): AppThemeMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromName(name: String): AppThemeMode =
            entries.firstOrNull { it.name == name } ?: DARK
    }
}

data class Coord(val x: Int, val y: Int)

data class GameSettings(
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val threeSixesPenalty: Boolean = true,
    val extraTurnOnCapture: Boolean = true,
    val extraTurnOnHome: Boolean = true,
    val safeStartSquares: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val fastAnimations: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val safePairs: Boolean = true,
    val soundEnabled: Boolean = true,
    val turnTimerEnabled: Boolean = false
)

data class PlayerSlotConfig(
    val color: PlayerColor,
    val name: String,
    val type: PlayerType
)

data class Token(
    val color: PlayerColor,
    val id: Int,
    /** -1 = locked in starting yard, 0..50 = shared track, 51..55 = home column, 56 = finished home */
    val step: Int = -1
) {
    val isLocked: Boolean get() = step < 0
    val isHome: Boolean get() = step >= BoardPaths.HOME_STEP
    val isOnBoard: Boolean get() = step in 0 until BoardPaths.HOME_STEP
    val key: String get() = "${color.name}_$id"
}

data class Player(
    val color: PlayerColor,
    val name: String,
    val type: PlayerType,
    val tokens: List<Token>
) {
    val homeCount: Int get() = tokens.count { it.isHome }
    val hasWon: Boolean get() = homeCount == BoardPaths.TOKENS_PER_PLAYER
}

data class MoveOption(
    val tokenId: Int,
    val color: PlayerColor,
    val fromStep: Int,
    val toStep: Int,
    val isUnlock: Boolean,
    val isFinish: Boolean,
    val captureTargets: List<Token>
)

data class MoveResult(
    val nextState: GameState,
    val movedToken: Token,
    val pathCoords: List<Coord>,
    val captured: List<CapturedInfo>,
    val reachedHome: Boolean,
    val playerFinishedRank: Int?,
    val grantedExtraTurn: Boolean,
    val message: String
)

data class CapturedInfo(
    val token: Token,
    val returnPath: List<Coord>
)

data class RollResult(
    val nextState: GameState,
    val value: Int,
    val legalMoves: List<MoveOption>,
    val forfeitedThreeSixes: Boolean,
    val noValidMoves: Boolean,
    val message: String
)

data class GameState(
    val mode: GameMode,
    val players: List<Player>,
    val currentTurnIndex: Int,
    val phase: GamePhase,
    val diceValue: Int,
    val consecutiveSixes: Int,
    val finishOrder: List<PlayerColor>,
    val settings: GameSettings,
    val statusMessage: String,
    val lastRollValue: Int = 0,
    val variant: GameVariant = GameVariant.CLASSIC
) {
    val currentPlayer: Player get() = players[currentTurnIndex]
    val winner: PlayerColor? get() = finishOrder.firstOrNull()
    val isGameOver: Boolean get() = phase == GamePhase.GAME_OVER
    val tokensToWin: Int get() = if (variant == GameVariant.QUICK) 1 else BoardPaths.TOKENS_PER_PLAYER
}
