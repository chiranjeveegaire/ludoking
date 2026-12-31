package com.cg.ludo.engine

import kotlin.random.Random

/**
 * Lightweight, fully offline strategic Ludo AI supporting Easy, Medium, and Hard difficulties.
 */
object LudoAi {

    fun chooseMove(
        state: GameState,
        legalMoves: List<MoveOption>,
        random: Random = Random.Default
    ): MoveOption? {
        if (legalMoves.isEmpty()) return null
        if (legalMoves.size == 1) return legalMoves.first()

        return when (state.settings.difficulty) {
            Difficulty.EASY -> {
                // Mostly random with a small chance to take obvious finishes/captures.
                val finishing = legalMoves.firstOrNull { it.isFinish }
                if (finishing != null && random.nextInt(100) < 45) return finishing
                val capturing = legalMoves.firstOrNull { it.captureTargets.isNotEmpty() }
                if (capturing != null && random.nextInt(100) < 35) return capturing
                legalMoves[random.nextInt(legalMoves.size)]
            }
            Difficulty.MEDIUM -> pickBest(state, legalMoves, hard = false, random = random)
            Difficulty.HARD -> pickBest(state, legalMoves, hard = true, random = random)
        }
    }

    private fun pickBest(
        state: GameState,
        legalMoves: List<MoveOption>,
        hard: Boolean,
        random: Random
    ): MoveOption {
        var bestScore = Int.MIN_VALUE
        val bestMoves = mutableListOf<MoveOption>()

        for (move in legalMoves) {
            val score = scoreMove(state, move, hard)
            if (score > bestScore) {
                bestScore = score
                bestMoves.clear()
                bestMoves.add(move)
            } else if (score == bestScore) {
                bestMoves.add(move)
            }
        }
        return bestMoves[random.nextInt(bestMoves.size)]
    }

    internal fun scoreMove(state: GameState, move: MoveOption, hard: Boolean): Int {
        val settings = state.settings
        val color = move.color
        val player = state.players.firstOrNull { it.color == color } ?: return 0
        var score = 0

        // 1. Finishing a token is highest priority (instant win in Quick mode).
        if (move.isFinish) {
            score += if (state.variant == GameVariant.QUICK) 500_000 else if (hard) 200_000 else 150_000
        }

        // 2. Capturing opponent tokens (higher bonus for capturing opponents further along).
        if (move.captureTargets.isNotEmpty()) {
            val victimProgress = move.captureTargets.sumOf { it.step.coerceAtLeast(1) }
            score += (if (hard) 90_000 else 70_000) + victimProgress * 900
        }

        // 3. Entering the safe home column.
        val enteringHomeCol = move.fromStep < BoardPaths.HOME_ENTRY_START &&
            move.toStep >= BoardPaths.HOME_ENTRY_START
        if (enteringHomeCol && !move.isFinish) {
            score += if (hard) 48_000 else 32_000
        }

        // 4. Unlocking a token from the yard with a 6.
        if (move.isUnlock) {
            val outCount = player.tokens.count { it.isOnBoard }
            score += if (outCount == 0) 85_000 else if (hard) 44_000 else 38_000
        }

        // 5. Threat and safety evaluation (including Safe Pair stack protection).
        val ownTokensAtStart = player.tokens.count { it.step == move.fromStep && !it.isLocked }
        val ownTokensAtDest = if (move.toStep < BoardPaths.HOME_ENTRY_START) {
            player.tokens.count { it.step == move.toStep && !it.isLocked }
        } else 0
        val isFromSafe = !move.isUnlock && (BoardPaths.isSafeStep(color, move.fromStep, settings) ||
            (settings.safePairs && ownTokensAtStart >= 2))
        val isToSafe = BoardPaths.isSafeStep(color, move.toStep, settings) ||
            (settings.safePairs && ownTokensAtDest >= 1 && move.toStep < BoardPaths.HOME_ENTRY_START)

        val currentThreats = if (move.isUnlock || isFromSafe) 0 else countThreatsAt(state, color, move.fromStep)
        val futureThreats = if (isToSafe || move.isFinish) 0 else countThreatsAt(state, color, move.toStep)

        if (isToSafe && !move.isFinish && !move.isUnlock) {
            score += if (hard) 18_000 else 10_000
        }

        // Escaping danger is very valuable, especially for advanced tokens.
        if (currentThreats > 0 && (isToSafe || futureThreats < currentThreats)) {
            val progressWeight = 1 + (move.fromStep / 10)
            score += (if (hard) 52_000 else 28_000) * progressWeight
        }

        // Avoid stepping into danger unless capturing or finishing.
        if (futureThreats > 0 && !isToSafe && move.captureTargets.isEmpty()) {
            val riskMultiplier = if (hard) 36_000 else 16_000
            val progressFactor = (move.toStep / 12) + 1
            score -= futureThreats * riskMultiplier * progressFactor
        }

        // Hard mode: don't carelessly abandon a safe spot to stand in danger.
        if (hard && isFromSafe && !move.isUnlock && !isToSafe && move.captureTargets.isEmpty()) {
            score -= if (futureThreats > 0) 42_000 else 6_000
        }

        // 6. Hard mode: evaluate offensive positioning (chasing unprotected opponent 1..6 steps ahead).
        if (hard && !move.isFinish && move.toStep < BoardPaths.HOME_ENTRY_START) {
            val chaseTargets = countChaseTargetsFrom(state, color, move.toStep)
            if (chaseTargets > 0) {
                score += chaseTargets * (if (isToSafe) 14_000 else 7_500)
            }
        }

        // 7. Split or form pairs depending on Safe Pairs rule.
        if (!settings.safePairs && ownTokensAtStart > 1 && !isFromSafe) {
            score += 8_000
        }

        // 8. Preference for advancing tokens further along home stretch (higher in Quick mode).
        val progressPts = if (state.variant == GameVariant.QUICK) 550 else if (hard) 260 else 180
        score += move.toStep * progressPts

        return score
    }

    private fun countThreatsAt(state: GameState, myColor: PlayerColor, myStep: Int): Int {
        if (myStep < 0 || myStep >= BoardPaths.HOME_ENTRY_START) return 0
        if (BoardPaths.isSafeStep(myColor, myStep, state.settings)) return 0
        var count = 0
        for (other in state.players) {
            if (other.color == myColor) continue
            for (tok in other.tokens) {
                if (!tok.isOnBoard || tok.step >= BoardPaths.HOME_ENTRY_START) continue
                val dist = BoardPaths.forwardStepsToHit(other.color, tok.step, myColor, myStep)
                if (dist != null && dist in 1..6) {
                    count++
                }
            }
        }
        return count
    }

    private fun countChaseTargetsFrom(state: GameState, myColor: PlayerColor, myStep: Int): Int {
        if (myStep < 0 || myStep >= BoardPaths.HOME_ENTRY_START) return 0
        var count = 0
        for (other in state.players) {
            if (other.color == myColor) continue
            for (tok in other.tokens) {
                if (!tok.isOnBoard || tok.step >= BoardPaths.HOME_ENTRY_START) continue
                if (BoardPaths.isSafeStep(other.color, tok.step, state.settings)) continue
                val dist = BoardPaths.forwardStepsToHit(myColor, myStep, other.color, tok.step)
                if (dist != null && dist in 1..6) {
                    count++
                }
            }
        }
        return count
    }
}
