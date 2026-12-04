package com.aistudio.familygames

import com.aistudio.familygames.data.RecordsLogic
import com.aistudio.familygames.engine.GameId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC §6.3 — records: losing never wipes progress, best = max, wins count.
 * TDD: written FIRST (RED), implementation follows.
 * The DataStore persistence itself needs Android; the merge rules are pure
 * and tested here (RecordsLogic), the store class delegates to them.
 */
class RecordsStoreTest {

    @Test
    fun bestScore_isMaxOfOldAndNew() {
        assertEquals(50, RecordsLogic.mergeBest(50, 30))
        assertEquals(50, RecordsLogic.mergeBest(30, 50))
        assertEquals(0, RecordsLogic.mergeBest(0, 0))
    }

    @Test
    fun loss_neverWipesBest() {
        // A loss with a lower score leaves the best untouched.
        val state = RecordsLogic.empty()
        val afterWin = RecordsLogic.recordMatch(state, GameId.SNAKE, rawScore = 12, won = true)
        val afterLoss = RecordsLogic.recordMatch(afterWin, GameId.SNAKE, rawScore = 3, won = false)
        assertEquals(12, afterLoss.bestScore(GameId.SNAKE))
        assertEquals(1, afterLoss.wins(GameId.SNAKE))
        assertEquals(2, afterLoss.played(GameId.SNAKE))
    }

    @Test
    fun loss_onlyAddsPlayedCount() {
        val state = RecordsLogic.recordMatch(RecordsLogic.empty(), GameId.FOOTBALL, rawScore = 0, won = false)
        assertEquals(0, state.bestScore(GameId.FOOTBALL))
        assertEquals(0, state.wins(GameId.FOOTBALL))
        assertEquals(1, state.played(GameId.FOOTBALL))
    }

    @Test
    fun wins_accumulateAcrossMatches() {
        var state = RecordsLogic.empty()
        repeat(3) { state = RecordsLogic.recordMatch(state, GameId.RACING, rawScore = 5, won = true) }
        assertEquals(3, state.wins(GameId.RACING))
        assertEquals(3, state.played(GameId.RACING))
    }

    @Test
    fun tournamentWin_countsSeparately() {
        var state = RecordsLogic.empty()
        state = RecordsLogic.recordTournament(state, playerIndex = 0, won = true)
        state = RecordsLogic.recordTournament(state, playerIndex = 0, won = false)
        assertEquals(1, state.tournamentWins(0))
        assertEquals(2, state.tournamentsPlayed(0))
    }

    @Test
    fun keys_areVersioned_v1() {
        // RecordsStore keys stay versioned v1_* so a future migration can
        // add player names (§12 Q8 cut) without colliding.
        assertTrue(RecordsLogic.keyForBest(GameId.SNAKE).startsWith("v1_"))
        assertTrue(RecordsLogic.keyForWins(GameId.SNAKE).startsWith("v1_"))
    }
}
