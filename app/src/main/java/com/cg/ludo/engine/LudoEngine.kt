package com.cg.ludo.engine

import kotlin.random.Random

/**
 * Pure, immutable, rule-based offline Ludo engine.
 */
object LudoEngine {

    fun defaultConfigs(mode: GameMode, count: Int): List<PlayerSlotConfig> {
        val clamped = count.coerceIn(2, 4)
        val colors = when (clamped) {
            2 -> listOf(PlayerColor.BLUE, PlayerColor.GREEN)
            3 -> listOf(PlayerColor.BLUE, PlayerColor.RED, PlayerColor.GREEN)
            else -> listOf(PlayerColor.BLUE, PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW)
        }
        return colors.mapIndexed { idx, color ->
            val isBot = mode == GameMode.PVC && idx > 0
            val name = if (isBot) "Bot $idx" else "Player ${idx + 1}"
            PlayerSlotConfig(
                color = color,
                name = name,
                type = if (isBot) PlayerType.BOT else PlayerType.HUMAN
            )
        }
    }

    fun createGame(
        mode: GameMode,
        slotConfigs: List<PlayerSlotConfig>,
        settings: GameSettings,
        variant: GameVariant = GameVariant.CLASSIC
    ): GameState {
        require(slotConfigs.size in 2..4) { "Ludo requires 2 to 4 players" }
        require(slotConfigs.map { it.color }.distinct().size == slotConfigs.size) {
            "Each player must have a unique color"
        }
        val ordered = slotConfigs.sortedBy { it.color.sortOrder }
        val players = ordered.map { cfg ->
            Player(
                color = cfg.color,
                name = cfg.name.trim().ifEmpty { cfg.color.label }.take(14),
                type = cfg.type,
                tokens = List(BoardPaths.TOKENS_PER_PLAYER) { id ->
                    val startStep = if (variant == GameVariant.QUICK && id == 0) 0 else -1
                    Token(color = cfg.color, id = id, step = startStep)
                }
            )
        }
        val first = players.first()
        return GameState(
            mode = mode,
            players = players,
            currentTurnIndex = 0,
            phase = GamePhase.WAIT_ROLL,
            diceValue = 1,
            consecutiveSixes = 0,
            finishOrder = emptyList(),
            settings = settings,
            statusMessage = "${first.name}'s turn — Roll dice",
            variant = variant
        )
    }

    fun getLegalMoves(state: GameState, diceValue: Int = state.diceValue): List<MoveOption> {
        if (state.isGameOver || diceValue !in 1..6) return emptyList()
        val player = state.currentPlayer
        if (player.color in state.finishOrder) return emptyList()

        val options = mutableListOf<MoveOption>()
        for (token in player.tokens) {
            if (token.isHome) continue
            val isUnlock = token.isLocked
            val targetStep = when {
                isUnlock && diceValue == 6 -> 0
                isUnlock -> continue
                token.step + diceValue <= BoardPaths.HOME_STEP -> token.step + diceValue
                else -> continue
            }
            val captureTargets = findCaptures(state, player.color, targetStep)
            options.add(
                MoveOption(
                    tokenId = token.id,
                    color = token.color,
                    fromStep = token.step,
                    toStep = targetStep,
                    isUnlock = isUnlock,
                    isFinish = targetStep == BoardPaths.HOME_STEP,
                    captureTargets = captureTargets
                )
            )
        }
        return options
    }

    fun findCaptures(state: GameState, moverColor: PlayerColor, targetStep: Int): List<Token> {
        if (targetStep < 0 || targetStep >= BoardPaths.HOME_ENTRY_START) return emptyList()
        val coord = BoardPaths.coordForStep(moverColor, targetStep) ?: return emptyList()
        if (BoardPaths.isSafeCoord(coord, state.settings)) return emptyList()

        val hits = mutableListOf<Token>()
        for (other in state.players) {
            if (other.color == moverColor) continue
            val matching = mutableListOf<Token>()
            for (t in other.tokens) {
                if (!t.isOnBoard || t.step >= BoardPaths.HOME_ENTRY_START) continue
                val tc = BoardPaths.coordForStep(t.color, t.step)
                if (tc == coord) {
                    matching.add(t)
                }
            }
            if (matching.isNotEmpty() && (!state.settings.safePairs || matching.size == 1)) {
                hits.addAll(matching)
            }
        }
        return hits
    }

    fun rollDice(state: GameState, forcedValue: Int? = null, random: Random = Random.Default): RollResult {
        require(state.phase == GamePhase.WAIT_ROLL) { "Cannot roll dice right now" }
        val value = forcedValue?.also { require(it in 1..6) { "Invalid dice value: $it" } }
            ?: random.nextInt(1, 7)

        val current = state.currentPlayer
        val nextSixes = if (value == 6) state.consecutiveSixes + 1 else 0

        if (state.settings.threeSixesPenalty && nextSixes >= 3) {
            val nextIdx = nextActivePlayerIndex(state.players, state.finishOrder, state.currentTurnIndex)
            val nextPlayer = state.players[nextIdx]
            val msg = "${current.name} rolled 3 sixes! Turn skipped"
            val updated = state.copy(
                currentTurnIndex = nextIdx,
                phase = GamePhase.WAIT_ROLL,
                diceValue = value,
                lastRollValue = value,
                consecutiveSixes = 0,
                statusMessage = "$msg • ${nextPlayer.name}'s turn"
            )
            return RollResult(
                nextState = updated,
                value = value,
                legalMoves = emptyList(),
                forfeitedThreeSixes = true,
                noValidMoves = true,
                message = msg
            )
        }

        val stateWithDice = state.copy(
            diceValue = value,
            lastRollValue = value,
            consecutiveSixes = nextSixes
        )
        val moves = getLegalMoves(stateWithDice, value)

        if (moves.isEmpty()) {
            val nextIdx = nextActivePlayerIndex(state.players, state.finishOrder, state.currentTurnIndex)
            val nextPlayer = state.players[nextIdx]
            val msg = "${current.name} rolled $value — no valid moves"
            val updated = stateWithDice.copy(
                currentTurnIndex = nextIdx,
                phase = GamePhase.WAIT_ROLL,
                consecutiveSixes = 0,
                statusMessage = "${nextPlayer.name}'s turn — Roll dice"
            )
            return RollResult(
                nextState = updated,
                value = value,
                legalMoves = emptyList(),
                forfeitedThreeSixes = false,
                noValidMoves = true,
                message = msg
            )
        }

        val hint = if (value == 6) "Rolled 6! Tap a glowing token" else "Tap a glowing token"
        val updated = stateWithDice.copy(
            phase = GamePhase.WAIT_MOVE,
            statusMessage = "${current.name}: $hint"
        )
        return RollResult(
            nextState = updated,
            value = value,
            legalMoves = moves,
            forfeitedThreeSixes = false,
            noValidMoves = false,
            message = hint
        )
    }

    fun applyMove(state: GameState, tokenId: Int): MoveResult? {
        if (state.phase != GamePhase.WAIT_MOVE) return null
        val legalMoves = getLegalMoves(state, state.diceValue)
        val move = legalMoves.firstOrNull { it.tokenId == tokenId } ?: return null

        val moverColor = state.currentPlayer.color
        val pathCoords = BoardPaths.buildStepPath(moverColor, move.fromStep, move.toStep)

        val captureMap = move.captureTargets.associateBy { it.key }
        val capturedInfos = move.captureTargets.map { victim ->
            val backPath = BoardPaths.buildStepPath(victim.color, victim.step, 0)
            CapturedInfo(token = victim, returnPath = backPath)
        }

        var updatedMovedToken: Token? = null
        val newPlayers = state.players.map { player ->
            val newTokens = player.tokens.map { tok ->
                when {
                    tok.color == moverColor && tok.id == tokenId -> {
                        val moved = tok.copy(step = move.toStep)
                        updatedMovedToken = moved
                        moved
                    }
                    tok.key in captureMap -> tok.copy(step = -1)
                    else -> tok
                }
            }
            player.copy(tokens = newTokens)
        }

        val updatedMover = newPlayers[state.currentTurnIndex]
        val newFinishOrder = state.finishOrder.toMutableList()
        var finishedRank: Int? = null
        if (updatedMover.homeCount >= state.tokensToWin && updatedMover.color !in newFinishOrder) {
            newFinishOrder.add(updatedMover.color)
            finishedRank = newFinishOrder.size
        }

        // Game ends when only 1 player remains unfinished (or all finished).
        val remainingPlayers = newPlayers.filter { it.color !in newFinishOrder }
        val isGameOver = remainingPlayers.size <= 1
        if (isGameOver && remainingPlayers.size == 1) {
            newFinishOrder.add(remainingPlayers.first().color)
        }

        val rolledSix = state.diceValue == 6
        val capturedAny = capturedInfos.isNotEmpty()
        val extraTurn = !isGameOver && finishedRank == null && (
            rolledSix ||
                (capturedAny && state.settings.extraTurnOnCapture) ||
                (move.isFinish && state.settings.extraTurnOnHome)
            )

        val nextIdx = if (isGameOver || extraTurn) {
            state.currentTurnIndex
        } else {
            nextActivePlayerIndex(newPlayers, newFinishOrder, state.currentTurnIndex)
        }
        val nextPhase = if (isGameOver) GamePhase.GAME_OVER else GamePhase.WAIT_ROLL
        val nextSixes = if (extraTurn && rolledSix) state.consecutiveSixes else 0

        val eventMsg = when {
            isGameOver -> {
                val winColor = newFinishOrder.firstOrNull()
                val winName = newPlayers.firstOrNull { it.color == winColor }?.name ?: updatedMover.name
                "$winName wins!"
            }
            finishedRank != null -> "${updatedMover.name} finished ${ordinal(finishedRank)}!"
            capturedAny -> "${updatedMover.name} captured a token!"
            move.isFinish -> "${updatedMover.name} reached home!"
            move.isUnlock -> "${updatedMover.name} entered the board"
            else -> ""
        }

        val statusMsg = when {
            isGameOver -> eventMsg
            extraTurn -> {
                val reason = when {
                    capturedAny && state.settings.extraTurnOnCapture -> "Capture bonus"
                    move.isFinish && state.settings.extraTurnOnHome -> "Home bonus"
                    else -> "Rolled 6"
                }
                "${updatedMover.name} — $reason! Roll again"
            }
            else -> "${newPlayers[nextIdx].name}'s turn — Roll dice"
        }

        val nextState = state.copy(
            players = newPlayers,
            currentTurnIndex = nextIdx,
            phase = nextPhase,
            consecutiveSixes = nextSixes,
            finishOrder = newFinishOrder,
            statusMessage = statusMsg
        )

        val finalMovedToken = updatedMovedToken ?: return null
        return MoveResult(
            nextState = nextState,
            movedToken = finalMovedToken,
            pathCoords = pathCoords,
            captured = capturedInfos,
            reachedHome = move.isFinish,
            playerFinishedRank = finishedRank,
            grantedExtraTurn = extraTurn,
            message = eventMsg
        )
    }

    fun nextActivePlayerIndex(
        players: List<Player>,
        finishOrder: List<PlayerColor>,
        currentIndex: Int
    ): Int {
        var idx = currentIndex
        repeat(players.size) {
            idx = (idx + 1) % players.size
            if (players[idx].color !in finishOrder) return idx
        }
        return currentIndex
    }

    fun ordinal(rank: Int): String = when (rank) {
        1 -> "1st"
        2 -> "2nd"
        3 -> "3rd"
        else -> "${rank}th"
    }
}
