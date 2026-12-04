package com.aistudio.familygames

import com.aistudio.familygames.engine.BotDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC §5 FAIR-AI CONTRACT — structural guarantees, unit-testable.
 * TDD: written FIRST (RED), implementation follows.
 *
 * The 20-game win-rate probe (§5.3) is a QA procedure, not a unit test.
 */
class BotFairnessTest {

    @Test
    fun reactionDelayRanges_matchSpec() {
        assertEquals(700..1100, BotDifficulty.EASY.reactionDelayMs)
        assertEquals(400..650, BotDifficulty.MEDIUM.reactionDelayMs)
        assertEquals(250..400, BotDifficulty.HARD.reactionDelayMs)
    }

    @Test
    fun hardReactionFloor_slowerThanGoodHuman() {
        // SPEC §5.1: Hard floor 250 ms is SLOWER than a good human's ~200 ms.
        // The bot wins by better decisions, not faster reflexes.
        assertTrue(BotDifficulty.HARD.reactionDelayMs.first >= 250)
    }

    @Test
    fun errorRates_matchSpec() {
        assertEquals(0.35, BotDifficulty.EASY.errorRate, 0.001)
        assertEquals(0.15, BotDifficulty.MEDIUM.errorRate, 0.001)
        assertEquals(0.05, BotDifficulty.HARD.errorRate, 0.001)
    }

    @Test
    fun errorRate_neverZero_hardIsBeatable() {
        // Hard must be hard, not impossible (§5.3): a 5% error rate stays.
        assertTrue(BotDifficulty.HARD.errorRate > 0.0)
    }

    @Test
    fun speedCap_identicalForBotAndHuman() {
        // Same max speed for bot and human at every level (§5.1 hard caps).
        for (level in BotDifficulty.values()) {
            assertEquals(1.0f, level.speedCapFactor, 0.0f)
        }
    }

    @Test
    fun fireCooldown_identicalAcrossLevels() {
        // Tanks: 0.8 s cooldown for humans AND bots (§3 G2, §5.1).
        for (level in BotDifficulty.values()) {
            assertEquals(800L, level.fireCooldownMs)
        }
    }

    @Test
    fun noFrozenStart() {
        // SPEC §5.1: at match start all players are unfrozen from frame 0.
        // The start-freeze window is 0 ms for every difficulty.
        for (level in BotDifficulty.values()) {
            assertEquals(0L, level.startFreezeMs)
        }
    }

    @Test
    fun racingSlickLiftOff_neverHundredPercent() {
        // Hard lifts off 90% — never 100% (§5.2 G3); the 10% miss is the error.
        assertTrue(BotDifficulty.HARD.slickLiftOffProbability < 1.0)
        assertEquals(0.40, BotDifficulty.EASY.slickLiftOffProbability, 0.001)
        assertEquals(0.70, BotDifficulty.MEDIUM.slickLiftOffProbability, 0.001)
        assertEquals(0.90, BotDifficulty.HARD.slickLiftOffProbability, 0.001)
    }

    @Test
    fun catchMomentTimingError_neverZero() {
        // Bots never stop pixel-perfect (§5.2 G8).
        assertTrue(BotDifficulty.HARD.catchMomentTimingError > 0.0)
        assertEquals(0.25, BotDifficulty.EASY.catchMomentTimingError, 0.001)
        assertEquals(0.12, BotDifficulty.MEDIUM.catchMomentTimingError, 0.001)
        assertEquals(0.05, BotDifficulty.HARD.catchMomentTimingError, 0.001)
    }

    @Test
    fun reactionDelay_sampleWithinRange() {
        // Sampling a reaction delay stays inside the declared range.
        val random = java.util.Random(42L)
        repeat(200) {
            for (level in BotDifficulty.values()) {
                val delay = level.sampleReactionDelayMs(random)
                assertTrue(delay in level.reactionDelayMs)
            }
        }
    }
}
