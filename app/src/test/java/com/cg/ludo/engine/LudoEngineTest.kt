package com.cg.ludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LudoEngineTest {

    @Test
    fun boardPaths_haveExactGeometryAndNoDuplicateCoords() {
        assertEquals(52, BoardPaths.GENERAL_TRACK.size)
        assertEquals(52, BoardPaths.GENERAL_TRACK.toSet().size)
        assertEquals(4, BoardPaths.STAR_SAFE_COORDS.size)
        for (color in PlayerColor.entries) {
            val path = BoardPaths.TOKEN_PATHS.getValue(color)
            assertEquals("Path length for $color", 57, path.size)
            assertEquals("Unique coords for $color", 57, path.toSet().size)
            assertEquals(BoardPaths.START_COORDS.getValue(color), path.first())
            assertEquals(BoardPaths.HOME_COLUMN.getValue(color).last(), path.last())
        }
    }

    @Test
    fun diceRoll_alwaysValidAndRejectsOutOfPhaseRoll() {
        val state = LudoEngine.createGame(GameMode.PVP, LudoEngine.defaultConfigs(GameMode.PVP, 2), GameSettings())
        val rng = Random(42)
        repeat(100) {
            val res = LudoEngine.rollDice(state, random = rng)
            assertTrue(res.value in 1..6)
        }
        val afterSix = LudoEngine.rollDice(state, forcedValue = 6)
        assertEquals(GamePhase.WAIT_MOVE, afterSix.nextState.phase)
        var threw = false
        try {
            LudoEngine.rollDice(afterSix.nextState, forcedValue = 3)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("Rolling during WAIT_MOVE must fail", threw)
    }

    @Test
    fun unlockWithSix_entersBoardAndGrantsExtraTurn() {
        val state = LudoEngine.createGame(GameMode.PVP, LudoEngine.defaultConfigs(GameMode.PVP, 2), GameSettings())
        // Non-6 with all tokens locked -> no valid moves -> turn passes
        val roll3 = LudoEngine.rollDice(state, forcedValue = 3)
        assertTrue(roll3.noValidMoves)
        assertEquals(PlayerColor.GREEN, roll3.nextState.currentPlayer.color)

        // Roll 6 -> unlocks token 0 to step 0 and keeps turn
        val roll6 = LudoEngine.rollDice(state, forcedValue = 6)
        assertFalse(roll6.noValidMoves)
        assertEquals(4, roll6.legalMoves.size)
        val moved = LudoEngine.applyMove(roll6.nextState, 0)!!
        assertEquals(0, moved.movedToken.step)
        assertTrue(moved.grantedExtraTurn)
        assertEquals(PlayerColor.BLUE, moved.nextState.currentPlayer.color)
        assertEquals(GamePhase.WAIT_ROLL, moved.nextState.phase)
    }

    @Test
    fun threeConsecutiveSixes_forfeitsTurnWhenEnabled() {
        val state = LudoEngine.createGame(
            GameMode.PVP,
            LudoEngine.defaultConfigs(GameMode.PVP, 2),
            GameSettings(threeSixesPenalty = true)
        ).copy(consecutiveSixes = 2)

        val thirdSix = LudoEngine.rollDice(state, forcedValue = 6)
        assertTrue(thirdSix.forfeitedThreeSixes)
        assertEquals(0, thirdSix.nextState.consecutiveSixes)
        assertEquals(PlayerColor.GREEN, thirdSix.nextState.currentPlayer.color)

        // With penalty disabled, 3rd six is allowed
        val noPenalty = state.copy(settings = state.settings.copy(threeSixesPenalty = false))
        val ok = LudoEngine.rollDice(noPenalty, forcedValue = 6)
        assertFalse(ok.forfeitedThreeSixes)
        assertFalse(ok.noValidMoves)
    }

    @Test
    fun captureOpponent_sendsToYardAndGrantsBonusTurn() {
        val blue = Player(
            PlayerColor.BLUE, "Blue", PlayerType.HUMAN,
            listOf(Token(PlayerColor.BLUE, 0, step = 1), Token(PlayerColor.BLUE, 1, -1), Token(PlayerColor.BLUE, 2, -1), Token(PlayerColor.BLUE, 3, -1))
        )
        // Coord of BLUE step 4 is (6,9). For GREEN (start 26), step to reach (6,9) is (52-26)+4 = 30.
        assertEquals(BoardPaths.coordForStep(PlayerColor.BLUE, 4), BoardPaths.coordForStep(PlayerColor.GREEN, 30))
        val green = Player(
            PlayerColor.GREEN, "Green", PlayerType.HUMAN,
            listOf(Token(PlayerColor.GREEN, 0, step = 30), Token(PlayerColor.GREEN, 1, -1), Token(PlayerColor.GREEN, 2, -1), Token(PlayerColor.GREEN, 3, -1))
        )
        val state = GameState(
            mode = GameMode.PVP,
            players = listOf(blue, green),
            currentTurnIndex = 0,
            phase = GamePhase.WAIT_ROLL,
            diceValue = 1,
            consecutiveSixes = 0,
            finishOrder = emptyList(),
            settings = GameSettings(extraTurnOnCapture = true),
            statusMessage = ""
        )
        val roll = LudoEngine.rollDice(state, forcedValue = 3)
        val move = LudoEngine.applyMove(roll.nextState, 0)!!
        assertEquals(1, move.captured.size)
        assertEquals(PlayerColor.GREEN, move.captured.first().token.color)
        assertEquals(-1, move.nextState.players[1].tokens[0].step)
        assertTrue(move.grantedExtraTurn)
        assertEquals(PlayerColor.BLUE, move.nextState.currentPlayer.color)
    }

    @Test
    fun safeStarSquare_preventsCapture() {
        // Star square (2,8) is BLUE step 8 and RED step 47 (or GREEN step 34).
        val blueStep = 8
        val starCoord = BoardPaths.coordForStep(PlayerColor.BLUE, blueStep)!!
        assertTrue(starCoord in BoardPaths.STAR_SAFE_COORDS)
        val greenStepOnStar = BoardPaths.TOKEN_PATHS.getValue(PlayerColor.GREEN).indexOf(starCoord)
        assertTrue(greenStepOnStar in 0 until 51)

        val state = GameState(
            mode = GameMode.PVP,
            players = listOf(
                Player(PlayerColor.BLUE, "Blue", PlayerType.HUMAN, listOf(Token(PlayerColor.BLUE, 0, 5), Token(PlayerColor.BLUE, 1, -1), Token(PlayerColor.BLUE, 2, -1), Token(PlayerColor.BLUE, 3, -1))),
                Player(PlayerColor.GREEN, "Green", PlayerType.HUMAN, listOf(Token(PlayerColor.GREEN, 0, greenStepOnStar), Token(PlayerColor.GREEN, 1, -1), Token(PlayerColor.GREEN, 2, -1), Token(PlayerColor.GREEN, 3, -1)))
            ),
            currentTurnIndex = 0,
            phase = GamePhase.WAIT_ROLL,
            diceValue = 1,
            consecutiveSixes = 0,
            finishOrder = emptyList(),
            settings = GameSettings(),
            statusMessage = ""
        )
        val roll = LudoEngine.rollDice(state, forcedValue = 3)
        val move = LudoEngine.applyMove(roll.nextState, 0)!!
        assertTrue(move.captured.isEmpty())
        assertEquals(greenStepOnStar, move.nextState.players[1].tokens[0].step)
    }

    @Test
    fun exactHomeFinish_preventsOvershootAndDetectsWin() {
        val blue = Player(
            PlayerColor.BLUE, "Blue", PlayerType.HUMAN,
            listOf(
                Token(PlayerColor.BLUE, 0, 56),
                Token(PlayerColor.BLUE, 1, 56),
                Token(PlayerColor.BLUE, 2, 56),
                Token(PlayerColor.BLUE, 3, 54)
            )
        )
        val green = Player(
            PlayerColor.GREEN, "Green", PlayerType.HUMAN,
            listOf(Token(PlayerColor.GREEN, 0, 10), Token(PlayerColor.GREEN, 1, -1), Token(PlayerColor.GREEN, 2, -1), Token(PlayerColor.GREEN, 3, -1))
        )
        val state = GameState(
            mode = GameMode.PVP,
            players = listOf(blue, green),
            currentTurnIndex = 0,
            phase = GamePhase.WAIT_ROLL,
            diceValue = 1,
            consecutiveSixes = 0,
            finishOrder = emptyList(),
            settings = GameSettings(),
            statusMessage = ""
        )

        // Rolling 3 overshoots step 56 -> no legal move
        val overshoot = LudoEngine.rollDice(state, forcedValue = 3)
        assertTrue(overshoot.noValidMoves)

        // Rolling 2 finishes token 3 exactly -> game over, Blue wins!
        val winRoll = LudoEngine.rollDice(state, forcedValue = 2)
        val winMove = LudoEngine.applyMove(winRoll.nextState, 3)!!
        assertTrue(winMove.reachedHome)
        assertEquals(1, winMove.playerFinishedRank)
        assertTrue(winMove.nextState.isGameOver)
        assertEquals(PlayerColor.BLUE, winMove.nextState.winner)
        assertEquals(listOf(PlayerColor.BLUE, PlayerColor.GREEN), winMove.nextState.finishOrder)
    }

    @Test
    fun invalidMove_rejectedSafely() {
        val state = LudoEngine.createGame(GameMode.PVP, LudoEngine.defaultConfigs(GameMode.PVP, 2), GameSettings())
        val roll = LudoEngine.rollDice(state, forcedValue = 6)
        assertNull(LudoEngine.applyMove(roll.nextState, 99))
        assertNull(LudoEngine.applyMove(state, 0)) // wrong phase
    }

    @Test
    fun ai_prefersFinishAndCaptureOverPlainMove() {
        val blue = Player(
            PlayerColor.BLUE, "Bot", PlayerType.BOT,
            listOf(
                Token(PlayerColor.BLUE, 0, 54), // rolling 2 finishes!
                Token(PlayerColor.BLUE, 1, 10), // plain move
                Token(PlayerColor.BLUE, 2, 1),  // capture check if needed
                Token(PlayerColor.BLUE, 3, -1)
            )
        )
        val green = Player(
            PlayerColor.GREEN, "Green", PlayerType.HUMAN,
            listOf(Token(PlayerColor.GREEN, 0, 20), Token(PlayerColor.GREEN, 1, -1), Token(PlayerColor.GREEN, 2, -1), Token(PlayerColor.GREEN, 3, -1))
        )
        for (diff in listOf(Difficulty.MEDIUM, Difficulty.HARD)) {
            val state = GameState(
                mode = GameMode.PVC,
                players = listOf(blue, green),
                currentTurnIndex = 0,
                phase = GamePhase.WAIT_MOVE,
                diceValue = 2,
                consecutiveSixes = 0,
                finishOrder = emptyList(),
                settings = GameSettings(difficulty = diff),
                statusMessage = ""
            )
            val legal = LudoEngine.getLegalMoves(state, 2)
            val chosen = LudoAi.chooseMove(state, legal, Random(1))
            assertNotNull(chosen)
            assertEquals("Difficulty $diff should finish token 0", 0, chosen!!.tokenId)
        }
    }

    @Test
    fun serializer_roundTripsSettingsAndGameState() {
        val settings = GameSettings(
            difficulty = Difficulty.HARD,
            threeSixesPenalty = false,
            extraTurnOnCapture = true,
            extraTurnOnHome = false,
            safeStartSquares = true,
            hapticsEnabled = false,
            fastAnimations = true,
            themeMode = AppThemeMode.EYE_SAFETY
        )
        val decodedSettings = GameSerializer.decodeSettings(GameSerializer.encodeSettings(settings))
        assertEquals(settings, decodedSettings)
        for (tm in AppThemeMode.entries) {
            val s = GameSettings(themeMode = tm)
            assertEquals(tm, GameSerializer.decodeSettings(GameSerializer.encodeSettings(s)).themeMode)
        }

        val game = LudoEngine.createGame(GameMode.PVC, LudoEngine.defaultConfigs(GameMode.PVC, 3), settings)
        val roll = LudoEngine.rollDice(game, forcedValue = 6)
        val afterMove = LudoEngine.applyMove(roll.nextState, 0)!!.nextState
        val encoded = GameSerializer.encodeGame(afterMove)
        val decoded = GameSerializer.decodeGame(encoded)
        assertNotNull(decoded)
        assertEquals(afterMove.mode, decoded!!.mode)
        assertEquals(afterMove.players.size, decoded.players.size)
        assertEquals(afterMove.currentTurnIndex, decoded.currentTurnIndex)
        assertEquals(afterMove.players[0].tokens[0].step, decoded.players[0].tokens[0].step)
        assertEquals(afterMove.settings, decoded.settings)
    }

    @Test
    fun serializerAndBoardPaths_handleMalformedInputSafely() {
        assertEquals(GameSettings(), GameSerializer.decodeSettings(null))
        assertEquals(GameSettings(), GameSerializer.decodeSettings("corrupt"))
        assertNull(GameSerializer.decodeGame("v1|BAD"))
        assertNull(GameSerializer.decodeGame("v1|PVC|0|WAIT_ROLL|2|0|0||MEDIUM,1,1,1,1,1,1,DARK|BLUE,A,HUMAN,99:-1:-1:-1;GREEN,B,BOT,-1:-1:-1:-1|ok"))
        assertNull(GameSerializer.decodeGame("v1|PVC|0|WAIT_ROLL|2|0|0||MEDIUM,1,1,1,1,1,1,DARK|BLUE,A,HUMAN,-1:-1:-1:-1;BLUE,B,BOT,-1:-1:-1:-1|ok"))

        // Invalid finishOrder entries are filtered out instead of crashing winner standings
        val withBadFinish = GameSerializer.decodeGame(
            "v1|PVC|0|GAME_OVER|6|0|6|RED,BLUE,BLUE,GREEN|MEDIUM,1,1,1,1,1,1,DARK|BLUE,A,HUMAN,56:56:56:56;GREEN,B,BOT,1:2:3:4|done"
        )
        assertNotNull(withBadFinish)
        assertEquals(listOf(PlayerColor.BLUE, PlayerColor.GREEN), withBadFinish!!.finishOrder)

        // Out-of-range token step/id falls back cleanly instead of throwing NPE/IOOBE
        val weirdPos = BoardPaths.visualPosition(Token(PlayerColor.BLUE, id = 9, step = 99))
        assertTrue(weirdPos.first > 0f && weirdPos.second > 0f)
    }

    @Test
    fun quickMode_startsWithOneTokenOutAndWinsOnFirstHome() {
        val state = LudoEngine.createGame(
            GameMode.PVP,
            LudoEngine.defaultConfigs(GameMode.PVP, 2),
            GameSettings(),
            GameVariant.QUICK
        )
        assertEquals(0, state.players[0].tokens[0].step)
        assertEquals(-1, state.players[0].tokens[1].step)
        assertEquals(1, state.tokensToWin)

        val almostWon = state.copy(
            players = listOf(
                state.players[0].copy(
                    tokens = listOf(
                        Token(PlayerColor.BLUE, 0, 54),
                        Token(PlayerColor.BLUE, 1, -1),
                        Token(PlayerColor.BLUE, 2, -1),
                        Token(PlayerColor.BLUE, 3, -1)
                    )
                ),
                state.players[1]
            )
        )
        val roll = LudoEngine.rollDice(almostWon, forcedValue = 2)
        val move = LudoEngine.applyMove(roll.nextState, 0)!!
        assertTrue(move.reachedHome)
        assertTrue(move.nextState.isGameOver)
        assertEquals(PlayerColor.BLUE, move.nextState.winner)

        val roundTrip = GameSerializer.decodeGame(GameSerializer.encodeGame(move.nextState))
        assertNotNull(roundTrip)
        assertEquals(GameVariant.QUICK, roundTrip!!.variant)
    }

    @Test
    fun safePairs_protectsTwoSameColorTokensWhenEnabled() {
        // Coord of BLUE step 4 is GREEN step 30.
        val blue = Player(
            PlayerColor.BLUE, "Blue", PlayerType.HUMAN,
            listOf(Token(PlayerColor.BLUE, 0, 1), Token(PlayerColor.BLUE, 1, -1), Token(PlayerColor.BLUE, 2, -1), Token(PlayerColor.BLUE, 3, -1))
        )
        val greenPair = Player(
            PlayerColor.GREEN, "Green", PlayerType.HUMAN,
            listOf(Token(PlayerColor.GREEN, 0, 30), Token(PlayerColor.GREEN, 1, 30), Token(PlayerColor.GREEN, 2, -1), Token(PlayerColor.GREEN, 3, -1))
        )
        val stateSafe = GameState(
            mode = GameMode.PVP,
            players = listOf(blue, greenPair),
            currentTurnIndex = 0,
            phase = GamePhase.WAIT_ROLL,
            diceValue = 1,
            consecutiveSixes = 0,
            finishOrder = emptyList(),
            settings = GameSettings(safePairs = true),
            statusMessage = ""
        )
        val rSafe = LudoEngine.rollDice(stateSafe, forcedValue = 3)
        val mSafe = LudoEngine.applyMove(rSafe.nextState, 0)!!
        assertTrue("Pair of same-color tokens should be protected when safePairs=true", mSafe.captured.isEmpty())

        val stateUnsafe = stateSafe.copy(settings = GameSettings(safePairs = false))
        val rUnsafe = LudoEngine.rollDice(stateUnsafe, forcedValue = 3)
        val mUnsafe = LudoEngine.applyMove(rUnsafe.nextState, 0)!!
        assertEquals(2, mUnsafe.captured.size)
    }
}
