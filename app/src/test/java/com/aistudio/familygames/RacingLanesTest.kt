package com.aistudio.familygames

import com.aistudio.familygames.games.racing.RacingLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC §3 G3 + §8.1 — racing: equal lap distance per lane, slick positions
 * mirrored, spin-out on full-speed slick hit, finishing order.
 * TDD: written FIRST (RED), implementation follows.
 */
class RacingLanesTest {

    private fun game(players: Int = 4) = RacingLogic(playerCount = players, random = java.util.Random(1L))

    @Test
    fun lapDistance_equalForEveryLane() {
        val game = game()
        val distances = (0 until 4).map { game.lapDistance(it) }
        assertTrue(distances.all { it == distances[0] })
    }

    @Test
    fun slickPositions_mirroredAcrossLanes() {
        val game = game()
        val slicks0 = game.slickFractions(0)
        for (p in 1 until 4) assertEquals(slicks0, game.slickFractions(p))
        assertEquals(listOf(0.25f, 0.5f, 0.75f), slicks0)
    }

    @Test
    fun bothPlayersCanActAtStart_first100ms() {
        val game = game(2)
        assertTrue(game.canAct(0))
        assertTrue(game.canAct(1))
    }

    @Test
    fun fullSpeedSlickHit_spinsOutFor700ms() {
        val game = game(2)
        // Accelerate to top speed, then hold through the first slick at 25%.
        game.setHolding(0, true)
        var spun = false
        var guard = 0
        while (!game.isSpinning(0) && guard++ < 200) game.tick(50)
        assertTrue("expected a spin-out on the slick at full speed", game.isSpinning(0))
        spun = game.isSpinning(0)
        assertTrue(spun)
        // The spin lasts 700 ms: still spinning 500 ms in, free after 700 ms.
        game.tick(500)
        assertTrue(game.isSpinning(0))
        game.tick(300)
        assertTrue(!game.isSpinning(0))
    }

    @Test
    fun liftingOffBeforeSlick_avoidsSpin() {
        val game = game(2)
        game.setHolding(0, true)
        // Accelerate to top speed, then lift off at 20% of the lap: the car
        // coasts through the slick at 25% below the safe speed, so no spin.
        var guard = 0
        while (game.distance(0) < 0.20f && guard++ < 200) game.tick(50)
        game.setHolding(0, false)
        var spun = false
        guard = 0
        while (game.distance(0) < 0.30f && guard++ < 200) {
            game.tick(50)
            if (game.isSpinning(0)) spun = true
        }
        assertTrue("car should have crossed the slick at 25%", game.distance(0) > 0.25f)
        assertTrue(!spun)
    }

    @Test
    fun firstAcrossLineAfter3Laps_wins() {
        val game = game(2)
        game.setHolding(0, true)
        game.setHolding(1, false) // P2 never accelerates: P1 wins
        var guard = 0
        while (!game.isFinished && guard++ < 2000) game.tick(50)
        assertTrue(game.isFinished)
        val result = game.result!!
        assertEquals(1, result.ranks[0])
        assertEquals(2, result.ranks[1])
    }

    @Test
    fun allLanes_sameTopSpeed() {
        val game = game()
        for (p in 0 until 4) assertEquals(game.topSpeed(0), game.topSpeed(p), 0.0f)
    }
}
