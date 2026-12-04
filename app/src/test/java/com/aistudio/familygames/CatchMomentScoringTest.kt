package com.aistudio.familygames

import com.aistudio.familygames.games.catchmoment.CatchMomentLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC §3 G8 + §8.1 — Catch the Moment: zone scoring 0–100, shrink schedule,
 * sweep speedup, sudden death. TDD: written FIRST (RED), implementation follows.
 */
class CatchMomentScoringTest {

    private fun game(players: Int = 2) = CatchMomentLogic(playerCount = players, random = java.util.Random(1L))

    @Test
    fun bothPlayersCanActAtStart_first100ms() {
        val game = game()
        assertTrue(game.canAct(0))
        assertTrue(game.canAct(1))
    }

    @Test
    fun centreHit_scores100() {
        val game = game()
        game.setZoneForTest(0, center = 0.5f, size = 0.30f)
        game.setMarkerForTest(0, 0.5f)
        assertEquals(100, game.stop(0))
    }

    @Test
    fun zoneEdge_scores10() {
        val game = game()
        game.setZoneForTest(0, center = 0.5f, size = 0.30f)
        game.setMarkerForTest(0, 0.65f) // edge of zone: centre 0.5 + size/2 0.15
        assertEquals(10, game.stop(0))
    }

    @Test
    fun outsideZone_scores0() {
        val game = game()
        game.setZoneForTest(0, center = 0.5f, size = 0.30f)
        game.setMarkerForTest(0, 0.9f)
        assertEquals(0, game.stop(0))
    }

    @Test
    fun halfwayToEdge_scores55() {
        val game = game()
        game.setZoneForTest(0, center = 0.5f, size = 0.30f)
        game.setMarkerForTest(0, 0.575f) // halfway between centre and edge
        assertEquals(55, game.stop(0))
    }

    @Test
    fun zoneShrinks_round1_30pct_round10_8pct() {
        val game = game()
        assertEquals(0.30f, game.zoneSizeForRound(1), 0.001f)
        assertEquals(0.08f, game.zoneSizeForRound(10), 0.001f)
        // Monotonically shrinking.
        for (r in 1 until 10) {
            assertTrue(game.zoneSizeForRound(r) > game.zoneSizeForRound(r + 1))
        }
    }

    @Test
    fun sweepSpeedsUp_round1_1200ms_round10_550ms() {
        val game = game()
        assertEquals(1200L, game.sweepPeriodMsForRound(1))
        assertEquals(550L, game.sweepPeriodMsForRound(10))
        for (r in 1 until 10) {
            assertTrue(game.sweepPeriodMsForRound(r) > game.sweepPeriodMsForRound(r + 1))
        }
    }

    @Test
    fun suddenDeathZone_is5pct() {
        val game = game()
        assertEquals(0.05f, game.suddenDeathZoneSize, 0.001f)
    }

    @Test
    fun roundEnds_whenAllPlayersStopped() {
        val game = game()
        assertEquals(1, game.currentRound)
        game.stop(0)
        assertEquals(1, game.currentRound)
        game.stop(1)
        assertEquals(2, game.currentRound)
    }

    @Test
    fun totalScore_isSumOfRoundScores() {
        val game = game()
        game.setZoneForTest(0, center = 0.5f, size = 0.30f)
        game.setMarkerForTest(0, 0.5f)
        game.stop(0) // 100
        game.setZoneForTest(1, center = 0.5f, size = 0.30f)
        game.setMarkerForTest(1, 0.9f)
        game.stop(1) // 0
        assertEquals(100, game.totalPoints(0))
        assertEquals(0, game.totalPoints(1))
    }

    @Test
    fun tenRounds_thenFinishedOrSuddenDeath() {
        val game = game()
        var guard = 0
        while (!game.isFinished && guard++ < 50) {
            for (p in 0 until 2) game.stop(p)
        }
        assertTrue(game.isFinished)
        assertTrue(game.result != null)
    }
}
