package com.cg.ludo.engine

/**
 * Zero-dependency compact string serializer for persisting GameState & GameSettings in SharedPreferences.
 */
object GameSerializer {
    private const val DELIM = "|"
    private const val ITEM_DELIM = ";"
    private const val FIELD_DELIM = ","

    fun encodeSettings(s: GameSettings): String = listOf(
        s.difficulty.name,
        b(s.threeSixesPenalty),
        b(s.extraTurnOnCapture),
        b(s.extraTurnOnHome),
        b(s.safeStartSquares),
        b(s.hapticsEnabled),
        b(s.fastAnimations),
        s.themeMode.name,
        b(s.safePairs),
        b(s.soundEnabled),
        b(s.turnTimerEnabled)
    ).joinToString(FIELD_DELIM)

    fun decodeSettings(raw: String?): GameSettings {
        if (raw.isNullOrBlank()) return GameSettings()
        return try {
            val p = raw.split(FIELD_DELIM)
            if (p.size < 7) return GameSettings()
            GameSettings(
                difficulty = Difficulty.fromName(p[0]),
                threeSixesPenalty = p[1] == "1",
                extraTurnOnCapture = p[2] == "1",
                extraTurnOnHome = p[3] == "1",
                safeStartSquares = p[4] == "1",
                hapticsEnabled = p[5] == "1",
                fastAnimations = p[6] == "1",
                themeMode = if (p.size >= 8) AppThemeMode.fromName(p[7]) else AppThemeMode.DARK,
                safePairs = if (p.size >= 9) p[8] == "1" else true,
                soundEnabled = if (p.size >= 10) p[9] == "1" else true,
                turnTimerEnabled = if (p.size >= 11) p[10] == "1" else false
            )
        } catch (_: Exception) {
            GameSettings()
        }
    }

    fun encodeGame(state: GameState): String {
        val playersPart = state.players.joinToString(ITEM_DELIM) { p ->
            val safeName = p.name.replace(DELIM, " ").replace(ITEM_DELIM, " ").replace(FIELD_DELIM, " ")
            val steps = p.tokens.joinToString(":") { it.step.toString() }
            "${p.color.name}$FIELD_DELIM$safeName$FIELD_DELIM${p.type.name}$FIELD_DELIM$steps"
        }
        val finishPart = state.finishOrder.joinToString(FIELD_DELIM) { it.name }
        val safeMsg = state.statusMessage.replace(DELIM, " ")
        return listOf(
            "v1",
            state.mode.name,
            state.currentTurnIndex.toString(),
            state.phase.name,
            state.diceValue.toString(),
            state.consecutiveSixes.toString(),
            state.lastRollValue.toString(),
            finishPart,
            encodeSettings(state.settings),
            playersPart,
            safeMsg,
            state.variant.name
        ).joinToString(DELIM)
    }

    fun decodeGame(raw: String?): GameState? {
        if (raw.isNullOrBlank()) return null
        return try {
            val parts = raw.split(DELIM)
            if (parts.size < 11 || parts[0] != "v1") return null
            val mode = if (parts[1] == GameMode.PVC.name) GameMode.PVC else GameMode.PVP
            val turnIdx = parts[2].toInt()
            val phase = GamePhase.entries.firstOrNull { it.name == parts[3] } ?: return null
            val dice = parts[4].toInt().coerceIn(1, 6)
            val sixes = parts[5].toInt().coerceIn(0, 3)
            val lastRoll = parts[6].toInt().coerceIn(0, 6)
            val finishRaw = if (parts[7].isBlank()) emptyList()
            else parts[7].split(FIELD_DELIM).map { it.trim() }
            val settings = decodeSettings(parts[8])
            val players = parts[9].split(ITEM_DELIM).map { pStr ->
                val f = pStr.split(FIELD_DELIM)
                if (f.size < 4) return null
                val color = PlayerColor.entries.firstOrNull { it.name == f[0] } ?: return null
                val name = f[1].trim().ifEmpty { color.label }.take(14)
                val type = if (f[2] == PlayerType.BOT.name) PlayerType.BOT else PlayerType.HUMAN
                val steps = f[3].split(":").map { it.toInt() }
                if (steps.size != BoardPaths.TOKENS_PER_PLAYER) return null
                if (steps.any { it < -1 || it > BoardPaths.HOME_STEP }) return null
                Player(
                    color = color,
                    name = name,
                    type = type,
                    tokens = steps.mapIndexed { idx, s -> Token(color, idx, s) }
                )
            }
            if (players.size !in 2..4 || turnIdx !in players.indices) return null
            val validColors = players.map { it.color }.toSet()
            if (validColors.size != players.size) return null
            val finish = finishRaw
                .mapNotNull { rawColor -> PlayerColor.entries.firstOrNull { it.name == rawColor } }
                .filter { it in validColors }
                .distinct()
            val variant = if (parts.size >= 12 && parts[11] == GameVariant.QUICK.name) {
                GameVariant.QUICK
            } else {
                GameVariant.CLASSIC
            }
            GameState(
                mode = mode,
                players = players,
                currentTurnIndex = turnIdx,
                phase = phase,
                diceValue = dice,
                consecutiveSixes = sixes,
                finishOrder = finish,
                settings = settings,
                statusMessage = parts[10],
                lastRollValue = lastRoll,
                variant = variant
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun b(v: Boolean): String = if (v) "1" else "0"
}
