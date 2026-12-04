package com.aistudio.familygames

import com.aistudio.familygames.games.snake.SnakeLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC §3 G5 + §8.1 — snake: collision, growth, same-frame death tie-break,
 * food spawn rules (never within 1 cell of a head, never in a corner pocket).
 * TDD: written FIRST (RED), implementation follows.
 */
class SnakeLogicTest {

    private fun twoPlayerGame(seed: Long = 1L) = SnakeLogic(playerCount = 2, random = java.util.Random(seed))

    @Test
    fun bothPlayersCanActAtStart_first100ms() {
        val game = twoPlayerGame()
        assertTrue(game.canAct(0))
        assertTrue(game.canAct(1))
    }

    @Test
    fun snakeMovesForwardEachStep() {
        val game = twoPlayerGame()
        val headBefore = game.head(0)
        game.tick(150)
        val headAfter = game.head(0)
        assertEquals(headBefore.first + 1, headAfter.first) // P1 starts moving right
        assertEquals(headBefore.second, headAfter.second)
    }

    @Test
    fun turnLeft_turns90Degrees() {
        val game = twoPlayerGame()
        game.turnLeft(0) // right -> up
        game.tick(150)
        val head = game.head(0)
        assertEquals(5, head.first)
        assertEquals(7, head.second)
    }

    @Test
    fun turnRight_turns90Degrees() {
        val game = twoPlayerGame()
        game.turnRight(0) // right -> down
        game.tick(150)
        val head = game.head(0)
        assertEquals(5, head.first)
        assertEquals(9, head.second)
    }

    @Test
    fun eatingFood_growsByOneAndScoresOne() {
        val game = twoPlayerGame()
        val head = game.head(0)
        game.setFood(head.first + 1, head.second) // directly ahead
        val lenBefore = game.length(0)
        game.tick(150)
        assertEquals(lenBefore + 1, game.length(0))
        assertEquals(1, game.points(0))
    }

    @Test
    fun hittingWall_killsSnake() {
        val game = twoPlayerGame()
        game.turnLeft(0) // up, from row 8
        repeat(9) { game.tick(150) } // row 8 -> -1: wall at row 0
        assertFalse(game.isAlive(0))
        assertTrue(game.isFinished)
    }

    @Test
    fun selfCollision_killsSnake() {
        val game = SnakeLogic(playerCount = 2, initialLength = 5, random = java.util.Random(1L))
        game.turnLeft(0); game.tick(150) // up
        game.turnLeft(0); game.tick(150) // left
        game.turnLeft(0); game.tick(150) // down into own body
        assertFalse(game.isAlive(0))
    }

    @Test
    fun sameFrameDeath_higherPointsRanksHigher() {
        val game = twoPlayerGame()
        // Feed P1 once so it has more points than P2.
        val head = game.head(0)
        game.setFood(head.first + 1, head.second)
        game.tick(150)
        assertEquals(1, game.points(0))
        // Sync the deaths to the SAME tick: P1 turns up now (9 steps to the
        // wall from row 8 is 9; after one horizontal step it needs 8 more),
        // P2 turns down one tick later (8 steps from row 8 to the wall).
        game.tick(150) // both move horizontally once
        game.turnLeft(0) // P1: right -> up
        game.tick(150) // P1 climbs one cell; P2 slides left once more
        game.turnLeft(1) // P2: left -> down
        var guard = 0
        while ((game.isAlive(0) || game.isAlive(1)) && guard++ < 30) game.tick(150)
        assertFalse(game.isAlive(0))
        assertFalse(game.isAlive(1))
        assertTrue(game.isFinished)
        val result = game.result!!
        assertEquals(1, result.ranks[0]) // P1 (1 point) ranks above P2 (0 points)
        assertEquals(2, result.ranks[1])
    }

    @Test
    fun foodSpawn_neverNearHead_neverInCorner() {
        val game = twoPlayerGame(seed = 123L)
        repeat(100) {
            game.spawnFood()
            val (fx, fy) = game.food
            // Never in a corner pocket.
            assertFalse("food in corner ($fx,$fy)", (fx == 0 || fx == SnakeLogic.COLS - 1) && (fy == 0 || fy == SnakeLogic.ROWS - 1))
            // Never within 1 cell of any snake head.
            for (p in 0 until 2) {
                val (hx, hy) = game.head(p)
                val chebyshev = maxOf(kotlin.math.abs(fx - hx), kotlin.math.abs(fy - hy))
                assertTrue("food ($fx,$fy) within 1 cell of head ($hx,$hy)", chebyshev > 1)
            }
        }
    }

    @Test
    fun lastSnakeAlive_wins() {
        val game = twoPlayerGame()
        game.turnLeft(0)
        repeat(9) { game.tick(150) } // P1 dies on the wall
        assertTrue(game.isFinished)
        val result = game.result!!
        assertEquals(1, result.ranks[1]) // P2 survives -> 1st
        assertEquals(2, result.ranks[0])
    }
}
