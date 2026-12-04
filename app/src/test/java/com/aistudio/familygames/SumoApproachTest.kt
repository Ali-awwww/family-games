package com.aistudio.familygames

import com.aistudio.familygames.games.sumo.SumoLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * F1 regression (reviewer): the shipped Sumo had NO approach mechanic —
 * starts 60 units apart, PUSH_RANGE 14, nothing ever closed the distance,
 * so zero shoves could land and every round was decided by the 20 s
 * timeout tie-break (reviewer simulation: min distance 60.0, 0 shoves,
 * P2 won 3–0 on timeout). The fix is the automatic approach drift:
 * wrestlers close at 12 units/s combined, so shoves land well inside a
 * round, and any one-sided pressure ends the round by ring-out.
 */
class SumoApproachTest {

    /** The reviewer's exact simulation, re-run: both push every tick. */
    @Test
    fun sumo_bothPushing_shovesLand() {
        val game = SumoLogic()
        var minDist = Float.MAX_VALUE
        var shovesLanded = 0
        var ticks = 0
        while (ticks < 3750 && !game.isFinished) {
            val (ax, ay) = game.playerPos(0)
            val (bx, by) = game.playerPos(1)
            minDist = minOf(minDist, hypot(bx - ax, by - ay))
            // A landed shove displaces the foe by PUSH_FORCE in the call.
            val (fx0, fy0) = game.playerPos(1)
            game.push(0)
            val (fx1, fy1) = game.playerPos(1)
            if (hypot(fx1 - fx0, fy1 - fy0) > 0.01f) shovesLanded++
            val (gx0, gy0) = game.playerPos(0)
            game.push(1)
            val (gx1, gy1) = game.playerPos(0)
            if (hypot(gx1 - gx0, gy1 - gy0) > 0.01f) shovesLanded++
            game.tick(16)
            ticks++
        }
        assertTrue("drift must bring wrestlers within shove range (was 60.0)", minDist <= SumoLogic.PUSH_RANGE)
        assertTrue("at least one shove must land (was 0)", shovesLanded > 0)
    }

    /** One-sided pressure must end a round by ring-out, not by timeout. */
    @Test
    fun sumo_oneSidedPushing_roundEndsByRingOutBeforeTimeout() {
        val game = SumoLogic()
        var firstRoundWinTick = -1
        var ticks = 0
        while (ticks < 3750 && !game.isFinished) {
            game.push(0) // P0 shoves every tick; P1 never pushes, never dodges
            game.tick(16)
            ticks++
            if (firstRoundWinTick < 0 && game.roundWins(0) > 0) firstRoundWinTick = ticks
        }
        assertTrue("P0 must win a round", firstRoundWinTick > 0)
        assertTrue(
            "first round must end before the 20 s timeout (ring-out, not tie-break)",
            firstRoundWinTick * 16L < SumoLogic.ROUND_MS
        )
        assertTrue("one-sided pushing must win the match", game.isFinished)
        assertEquals(3, game.roundWins(0))
        assertEquals(0, game.roundWins(1))
    }

    /** Drift alone (no pushes at all) still closes the distance. */
    @Test
    fun sumo_driftAlone_closesToContactRange() {
        val game = SumoLogic()
        repeat(400) { game.tick(16) } // ~6.4 s, no pushes
        val (ax, ay) = game.playerPos(0)
        val (bx, by) = game.playerPos(1)
        val dist = hypot(bx - ax, by - ay)
        assertTrue("drift must close 60 -> within shove range, was $dist", dist <= SumoLogic.PUSH_RANGE)
    }
}
