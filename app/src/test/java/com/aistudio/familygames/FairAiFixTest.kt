package com.aistudio.familygames

import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.games.racing.RacingBot
import com.aistudio.familygames.games.racing.RacingLogic
import com.aistudio.familygames.games.snake.SnakeBotAction
import com.aistudio.familygames.games.snake.SnakeLogic
import com.aistudio.familygames.games.snake.snakeBotPreferredAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * F4 regression (reviewer): the fair-AI numbers deviated from SPEC §5.2
 * in three games — tanks aimed at every level (Easy 20° / Medium 10° /
 * Hard 3° vs random / ±20° / ±6°), racing re-rolled the lift decision
 * every frame (measured spins Easy 88% / Medium 3% / Hard 0% vs ~60% /
 * ~30% / ~10%), and the snake bot had no wall/body avoidance and no
 * go-straight branch. Air hockey also reused the G8 timing error as its
 * positioning error. These tests pin the spec numbers.
 */
class FairAiFixTest {

    // ---- Bot fields (§5.2) ------------------------------------------------

    @Test
    fun tankAimError_matchesSpec() {
        // Easy: null = fires in a RANDOM direction, never aims.
        assertEquals(null, BotDifficulty.EASY.tankAimErrorDegrees)
        assertEquals(20.0, BotDifficulty.MEDIUM.tankAimErrorDegrees!!, 0.001)
        assertEquals(6.0, BotDifficulty.HARD.tankAimErrorDegrees!!, 0.001)
    }

    @Test
    fun airHockeyPositionError_isItsOwnField() {
        // Its own field (§5.2 G6) — NOT the G8 timing error.
        assertEquals(10f, BotDifficulty.EASY.airHockeyPositionError, 0.001f)
        assertEquals(4.8f, BotDifficulty.MEDIUM.airHockeyPositionError, 0.001f)
        assertEquals(2f, BotDifficulty.HARD.airHockeyPositionError, 0.001f)
        assertTrue(BotDifficulty.HARD.airHockeyPositionError > 0f)
    }

    // ---- Racing: latched lift decision (§5.2 G3) ---------------------------

    /**
     * 30 races per level, all 4 racers bots of that level — the reviewer's
     * measurement, re-run against the latched decision. Spin rate must be
     * near 1 − lift probability (Easy ~60%, Medium ~30%, Hard ~10%):
     * lifting at the window entry always gets the speed below SAFE_SPEED
     * before the slick, and holding at full speed always spins.
     */
    @Test
    fun racing_spinRates_nearSpec() {
        val rates = BotDifficulty.values().associateWith { level ->
            measureSpinRate(level, races = 30, seed = 12345L)
        }
        val easy = rates.getValue(BotDifficulty.EASY)
        val medium = rates.getValue(BotDifficulty.MEDIUM)
        val hard = rates.getValue(BotDifficulty.HARD)
        assertTrue("Easy spin rate $easy must be near 60%", easy in 0.45..0.70)
        assertTrue("Medium spin rate $medium must be near 30%", medium in 0.18..0.42)
        assertTrue("Hard spin rate $hard must be near 10%", hard in 0.02..0.20)
        assertTrue("spin rates must order Easy > Medium > Hard", easy > medium && medium > hard)
    }

    /** One full measurement: fraction of slick encounters that end in a spin. */
    private fun measureSpinRate(level: BotDifficulty, races: Int, seed: Long): Double {
        val random = java.util.Random(seed)
        var encounters = 0
        var spins = 0
        repeat(races) {
            val logic = RacingLogic(4)
            val bot = RacingBot(4)
            val prevDist = FloatArray(4)
            var guard = 0
            while (!logic.isFinished && guard++ < 4000) {
                for (i in 0 until 4) {
                    if (logic.isFinished(i)) continue
                    logic.setHolding(i, bot.holding(i, logic.distance(i), logic.speed(i), level, random))
                }
                for (i in 0 until 4) prevDist[i] = logic.distance(i)
                logic.tick(16)
                // Slick crossings this tick (same check as RacingLogic.tick).
                for (i in 0 until 4) {
                    if (logic.isFinished(i)) continue
                    val lap = (logic.distance(i)).toInt()
                    for (frac in RacingLogic.SLICK_FRACTIONS) {
                        val slickPos = lap + frac
                        if (prevDist[i] < slickPos && logic.distance(i) >= slickPos) {
                            encounters++
                            if (logic.isSpinning(i)) spins++
                            break
                        }
                    }
                }
            }
        }
        assertTrue("must observe slick encounters", encounters > 0)
        return spins.toDouble() / encounters
    }

    // ---- Snake bot: go-straight + avoidance (§5.2 G5) ----------------------

    @Test
    fun snakeBot_foodStraightAhead_goesStraight() {
        // The shipped bot turned on every decision tick, even straight at food.
        val action = snakeBotPreferredAction(
            head = 5 to 8, dir = 1, food = 10 to 8,
            bodies = listOf(5 to 8, 4 to 8, 3 to 8),
            avoidWalls = true, avoidBodies = true
        )
        assertEquals(SnakeBotAction.STRAIGHT, action)
    }

    @Test
    fun snakeBot_foodToTheLeft_turnsLeft() {
        val action = snakeBotPreferredAction(
            head = 5 to 8, dir = 1, food = 5 to 3,
            bodies = listOf(5 to 8, 4 to 8, 3 to 8),
            avoidWalls = true, avoidBodies = true
        )
        assertEquals(SnakeBotAction.LEFT, action)
    }

    @Test
    fun snakeBot_foodToTheRight_turnsRight() {
        val action = snakeBotPreferredAction(
            head = 5 to 8, dir = 1, food = 5 to 13,
            bodies = listOf(5 to 8, 4 to 8, 3 to 8),
            avoidWalls = true, avoidBodies = true
        )
        assertEquals(SnakeBotAction.RIGHT, action)
    }

    @Test
    fun snakeBot_wallAhead_avoidsItWhenLevelAvoidsWalls() {
        // Head at (5,0) facing up, food behind (below): straight is a wall.
        val head = 5 to 0
        val food = 5 to 5
        val bodies = listOf(5 to 0, 5 to 1, 5 to 2)
        assertTrue(
            "Medium avoids walls: must not drive into the wall",
            snakeBotPreferredAction(head, 0, food, bodies, avoidWalls = true, avoidBodies = false)
                != SnakeBotAction.STRAIGHT
        )
        assertEquals(
            "Easy does not avoid walls: keeps going straight",
            SnakeBotAction.STRAIGHT,
            snakeBotPreferredAction(head, 0, food, bodies, avoidWalls = false, avoidBodies = false)
        )
    }

    @Test
    fun snakeBot_bodyAhead_avoidsItOnlyOnHard() {
        // Food straight ahead, but a body cell sits directly in the way.
        val head = 5 to 8
        val food = 10 to 8
        val bodies = listOf(5 to 8, 4 to 8, 3 to 8, 6 to 8)
        assertTrue(
            "Hard avoids bodies: must not drive into the body",
            snakeBotPreferredAction(head, 1, food, bodies, avoidWalls = true, avoidBodies = true)
                != SnakeBotAction.STRAIGHT
        )
        assertEquals(
            "Medium avoids walls only: keeps going straight at the food",
            SnakeBotAction.STRAIGHT,
            snakeBotPreferredAction(head, 1, food, bodies, avoidWalls = true, avoidBodies = false)
        )
    }

    @Test
    fun snakeBot_directionAccessor_matchesStart() {
        val game = SnakeLogic(2)
        assertEquals(1, game.direction(0)) // P1 starts moving right
        assertEquals(3, game.direction(1)) // P2 starts moving left
    }
}
