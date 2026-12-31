package com.cg.ludo.engine

/**
 * Pure 15x15 Ludo board geometry & path math.
 * Clockwise shared track of 52 cells plus 6-cell private home column per color (indices 0..56).
 */
object BoardPaths {
    const val GRID_SIZE = 15
    const val SHARED_LENGTH = 52
    const val SHARED_STEPS_BEFORE_HOME = 51 // steps 0..50 are on shared track
    const val HOME_ENTRY_START = 51
    const val HOME_STEP = 56
    const val TOKENS_PER_PLAYER = 4

    val GENERAL_TRACK: List<Coord> = buildList {
        addRange(6, 13, 6, 9)   // 0..4   (Blue start at 0)
        addRange(5, 8, 1, 8)    // 5..9
        addRange(0, 8, 0, 6)    // 10..12
        addRange(1, 6, 5, 6)    // 13..17 (Red start at 13)
        addRange(6, 5, 6, 1)    // 18..22
        addRange(6, 0, 8, 0)    // 23..25
        addRange(8, 1, 8, 5)    // 26..30 (Green start at 26)
        addRange(9, 6, 13, 6)   // 31..35
        addRange(14, 6, 14, 8)  // 36..38
        addRange(13, 8, 9, 8)   // 39..43 (Yellow start at 39)
        addRange(8, 9, 8, 13)   // 44..48
        addRange(8, 14, 6, 14)  // 49..51
    }

    private fun MutableList<Coord>.addRange(x1: Int, y1: Int, x2: Int, y2: Int) {
        if (x1 == x2) {
            val step = if (y2 >= y1) 1 else -1
            var y = y1
            while (true) {
                add(Coord(x1, y))
                if (y == y2) break
                y += step
            }
        } else {
            val step = if (x2 >= x1) 1 else -1
            var x = x1
            while (true) {
                add(Coord(x, y1))
                if (x == x2) break
                x += step
            }
        }
    }

    val START_INDEX: Map<PlayerColor, Int> = mapOf(
        PlayerColor.BLUE to 0,
        PlayerColor.RED to 13,
        PlayerColor.GREEN to 26,
        PlayerColor.YELLOW to 39
    )

    val START_COORDS: Map<PlayerColor, Coord> = mapOf(
        PlayerColor.BLUE to GENERAL_TRACK[0],   // (6, 13)
        PlayerColor.RED to GENERAL_TRACK[13],   // (1, 6)
        PlayerColor.GREEN to GENERAL_TRACK[26], // (8, 1)
        PlayerColor.YELLOW to GENERAL_TRACK[39] // (13, 8)
    )

    /** 4 neutral star safe squares located 8 steps ahead of each start square. */
    val STAR_SAFE_COORDS: Set<Coord> = setOf(
        GENERAL_TRACK[8],  // (2, 8)
        GENERAL_TRACK[21], // (6, 2)
        GENERAL_TRACK[34], // (12, 6)
        GENERAL_TRACK[47]  // (8, 12)
    )

    val HOME_COLUMN: Map<PlayerColor, List<Coord>> = mapOf(
        PlayerColor.BLUE to listOf(
            Coord(7, 13), Coord(7, 12), Coord(7, 11), Coord(7, 10), Coord(7, 9), Coord(7, 8)
        ),
        PlayerColor.RED to listOf(
            Coord(1, 7), Coord(2, 7), Coord(3, 7), Coord(4, 7), Coord(5, 7), Coord(6, 7)
        ),
        PlayerColor.GREEN to listOf(
            Coord(7, 1), Coord(7, 2), Coord(7, 3), Coord(7, 4), Coord(7, 5), Coord(7, 6)
        ),
        PlayerColor.YELLOW to listOf(
            Coord(13, 7), Coord(12, 7), Coord(11, 7), Coord(10, 7), Coord(9, 7), Coord(8, 7)
        )
    )

    /** Fractional grid coordinates (center of circular pawn slots inside each 6x6 yard). */
    val YARD_POSITIONS: Map<PlayerColor, List<Pair<Float, Float>>> = mapOf(
        PlayerColor.RED to listOf(1.9f to 1.9f, 4.1f to 1.9f, 1.9f to 4.1f, 4.1f to 4.1f),
        PlayerColor.GREEN to listOf(10.9f to 1.9f, 13.1f to 1.9f, 10.9f to 4.1f, 13.1f to 4.1f),
        PlayerColor.BLUE to listOf(1.9f to 10.9f, 4.1f to 10.9f, 1.9f to 13.1f, 4.1f to 13.1f),
        PlayerColor.YELLOW to listOf(10.9f to 10.9f, 13.1f to 10.9f, 10.9f to 13.1f, 13.1f to 13.1f)
    )

    /** Visual center coordinates inside each colored finish triangle for finished tokens. */
    val FINISH_ANCHORS: Map<PlayerColor, Pair<Float, Float>> = mapOf(
        PlayerColor.BLUE to (7.5f to 8.45f),
        PlayerColor.RED to (6.55f to 7.5f),
        PlayerColor.GREEN to (7.5f to 6.55f),
        PlayerColor.YELLOW to (8.45f to 7.5f)
    )

    val TOKEN_PATHS: Map<PlayerColor, List<Coord>> = PlayerColor.entries.associateWith { color ->
        val start = START_INDEX.getValue(color)
        val shared = List(SHARED_STEPS_BEFORE_HOME) { offset ->
            GENERAL_TRACK[(start + offset) % SHARED_LENGTH]
        }
        shared + HOME_COLUMN.getValue(color)
    }

    fun coordForStep(color: PlayerColor, step: Int): Coord? {
        if (step < 0 || step > HOME_STEP) return null
        return TOKEN_PATHS.getValue(color)[step]
    }

    /** Returns fractional board center (x, y) in 0..15 cell space. */
    fun visualPosition(token: Token): Pair<Float, Float> {
        val yardSlots = YARD_POSITIONS.getValue(token.color)
        val safeId = token.id.coerceIn(0, yardSlots.lastIndex)
        return when {
            token.isLocked -> yardSlots[safeId]
            token.isHome -> FINISH_ANCHORS.getValue(token.color)
            else -> {
                val c = coordForStep(token.color, token.step) ?: return yardSlots[safeId]
                (c.x + 0.5f) to (c.y + 0.5f)
            }
        }
    }

    fun isSafeCoord(coord: Coord, settings: GameSettings): Boolean {
        if (coord in STAR_SAFE_COORDS) return true
        if (settings.safeStartSquares && coord in START_COORDS.values) return true
        return false
    }

    fun isSafeStep(color: PlayerColor, step: Int, settings: GameSettings): Boolean {
        if (step < 0 || step >= HOME_ENTRY_START) return true
        val coord = coordForStep(color, step) ?: return true
        return isSafeCoord(coord, settings)
    }

    /**
     * Returns shared-track index (0..51) if the token is on the shared loop, else null.
     */
    fun sharedIndex(color: PlayerColor, step: Int): Int? {
        if (step !in 0 until SHARED_STEPS_BEFORE_HOME) return null
        return (START_INDEX.getValue(color) + step) % SHARED_LENGTH
    }

    /**
     * Returns forward steps along the shared loop for [attacker] to reach [target]'s position,
     * or null if unreachable (e.g., target is in home column or yard, or attacker passes into its own home first).
     */
    fun forwardStepsToHit(attackerColor: PlayerColor, attackerStep: Int, targetColor: PlayerColor, targetStep: Int): Int? {
        if (attackerStep < 0 || attackerStep >= SHARED_STEPS_BEFORE_HOME) return null
        if (targetStep < 0 || targetStep >= SHARED_STEPS_BEFORE_HOME) return null
        val aIdx = sharedIndex(attackerColor, attackerStep) ?: return null
        val tIdx = sharedIndex(targetColor, targetStep) ?: return null
        val dist = (tIdx - aIdx + SHARED_LENGTH) % SHARED_LENGTH
        if (dist == 0) return 0
        if (attackerStep + dist >= SHARED_STEPS_BEFORE_HOME) return null
        return dist
    }

    fun buildStepPath(color: PlayerColor, fromStep: Int, toStep: Int): List<Coord> {
        if (fromStep < 0) {
            return listOfNotNull(coordForStep(color, toStep))
        }
        val result = mutableListOf<Coord>()
        if (toStep >= fromStep) {
            for (s in (fromStep + 1)..toStep) {
                coordForStep(color, s)?.let(result::add)
            }
        } else {
            for (s in (fromStep - 1) downTo toStep.coerceAtLeast(0)) {
                coordForStep(color, s)?.let(result::add)
            }
        }
        return result
    }
}
