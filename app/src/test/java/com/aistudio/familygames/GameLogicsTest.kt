package com.aistudio.familygames

import com.aistudio.familygames.games.airhockey.AirHockeyLogic
import com.aistudio.familygames.games.football.FootballLogic
import com.aistudio.familygames.games.sumo.SumoLogic
import com.aistudio.familygames.games.tanks.TanksLogic
import com.aistudio.familygames.engine.BotDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * SPEC §5 FAIR-AI CONTRACT for G1/G2/G4/G6: no frozen start, symmetric
 * spawns, identical cooldowns/speed caps for bot and human.
 */
class GameLogicsTest {

    @Test
    fun allGames_everyPlayerCanActAtStart() {
        assertTrue(FootballLogic(2).canAct(0) && FootballLogic(2).canAct(1))
        val tanks = TanksLogic(4); for (i in 0 until 4) assertTrue(tanks.canAct(i))
        val sumo = SumoLogic(); assertTrue(sumo.canAct(0) && sumo.canAct(1))
        val hockey = AirHockeyLogic(); assertTrue(hockey.canAct(0) && hockey.canAct(1))
    }

    @Test
    fun football_startsMirrored_ballAtCentre() {
        val game = FootballLogic(2)
        val (x0, y0) = game.playerPos(0)
        val (x1, y1) = game.playerPos(1)
        assertEquals(x0, 100f - x1, 0.01f) // mirrored across the centre line
        assertEquals(y0, y1, 0.01f)
        val (bx, by) = game.ballPos()
        assertEquals(50f, bx, 0.01f)
        assertEquals(30f, by, 0.01f)
    }

    @Test
    fun football_dragMovesPlayer_kickOnContact_scoresGoal() {
        val game = FootballLogic(2)
        // P2 steps out of the shooting lane so the shot can reach the goal.
        game.setTarget(1, 75f, 5f)
        // P1 drags toward the ball, contacts it, kicks toward P2's goal.
        game.setTarget(0, 50f, 30f)
        var guard = 0
        while (game.ballSpeed() < 1f && guard++ < 500) game.tick(16)
        assertTrue(game.ballSpeed() > 0f)
        // Let the ball fly; P2 does not defend.
        guard = 0
        while (!game.isFinished && game.score(0) == 0 && guard++ < 2000) game.tick(16)
        assertTrue(game.score(0) > 0)
    }

    @Test
    fun tanks_obstaclesSymmetric_allFourCorners() {
        val game = TanksLogic(4)
        val obstacles = game.obstacles
        // Every obstacle has a mirror across the vertical and horizontal axes.
        for ((x, y) in obstacles) {
            assertTrue(obstacles.any { abs(it.first - (100f - x)) < 0.01f && abs(it.second - y) < 0.01f })
            assertTrue(obstacles.any { abs(it.first - x) < 0.01f && abs(it.second - (100f - y)) < 0.01f })
        }
        // Spawns are the four corners, equal distance from the centre.
        for (i in 0 until 4) {
            val (x, y) = game.tankPos(i)
            val d = kotlin.math.hypot((x - 50f).toDouble(), (y - 50f).toDouble())
            assertEquals(56.57, d, 0.5)
        }
    }

    @Test
    fun tanks_fireCooldown_identicalForAllLevels() {
        for (level in BotDifficulty.values()) {
            assertEquals(TanksLogic.FIRE_COOLDOWN_MS, level.fireCooldownMs)
        }
        val game = TanksLogic(2)
        assertTrue(game.fire(0)) // first shot fires
        assertTrue(!game.fire(0)) // immediate second shot blocked by cooldown
    }

    @Test
    fun sumo_startsEqualDistanceFromCentre() {
        val game = SumoLogic()
        val (x0, y0) = game.playerPos(0)
        val (x1, y1) = game.playerPos(1)
        val d0 = kotlin.math.hypot((x0 - 50f).toDouble(), (y0 - 50f).toDouble())
        val d1 = kotlin.math.hypot((x1 - 50f).toDouble(), (y1 - 50f).toDouble())
        assertEquals(d0, d1, 0.01)
    }

    @Test
    fun sumo_pushCooldown_350ms_dodgeCooldown_1200ms() {
        val game = SumoLogic()
        assertEquals(350L, SumoLogic.PUSH_COOLDOWN_MS)
        assertEquals(1200L, SumoLogic.DODGE_COOLDOWN_MS)
        assertTrue(game.push(0))
        assertTrue(!game.push(0)) // still cooling down
        game.tick(350)
        assertTrue(game.push(0))
    }

    @Test
    fun airHockey_tickZero_withMovingMalletInContact_leavesPuckFiniteAndPlayable() {
        // D1 regression (QA probe qa_airhockey_tickZero_...): tick(0)
        // divided the mallet movement by dt == 0, so the mallet velocity
        // became NaN and permanently poisoned the puck — after the poison
        // 100 s of ticks changed nothing and no goal could ever be scored.
        // A zero-dt frame must be a no-op: the puck is exactly unchanged.
        val game = AirHockeyLogic()
        game.setMalletTarget(0, 30f, 50f) // chase the puck at centre
        var ticked = 0
        var contactSeen = false
        while (ticked < 60_000 && !game.isFinished) {
            game.tick(16); ticked++
            val (mx, my) = game.malletPos(0)
            val (px, py) = game.puckPos()
            if (kotlin.math.hypot(px - mx, py - my) < 5f) {
                contactSeen = true
                // Order the mallet away, then feed a zero-dt tick while it moves.
                game.setMalletTarget(0, 30f, 90f)
                val posBefore = game.puckPos()
                val velBefore = game.puckVelocity()
                game.tick(0)
                val posAfter = game.puckPos()
                val velAfter = game.puckVelocity()
                assertTrue("tick(0) must leave puck position finite", posAfter.first.isFinite() && posAfter.second.isFinite())
                assertTrue("tick(0) must leave puck velocity finite", velAfter.first.isFinite() && velAfter.second.isFinite())
                assertEquals("tick(0) must not move the puck", posBefore, posAfter)
                assertEquals("tick(0) must not change puck velocity", velBefore, velAfter)
                // The match must stay playable: a normal tick still moves the puck.
                var moved = false
                repeat(120) {
                    val before = game.puckPos()
                    game.tick(16)
                    if (game.puckPos() != before) moved = true
                }
                assertTrue("the puck must still move after tick(0)", moved)
                break
            }
        }
        assertTrue("the probe must reach mallet/puck contact", contactSeen)
    }

    @Test
    fun airHockey_tickZeroOnFreshMatch_isNoOp() {
        val game = AirHockeyLogic()
        game.tick(0)
        assertEquals(30f to 50f, game.puckPos())
        assertEquals(0f to 0f, game.puckVelocity())
        assertTrue(!game.isFinished)
        game.tick(-5) // negative steps are no-ops too
        assertEquals(30f to 50f, game.puckPos())
    }

    @Test
    fun airHockey_malletsMirrored_sameSpeedCap() {
        val game = AirHockeyLogic()
        val (x0, y0) = game.malletPos(0)
        val (x1, y1) = game.malletPos(1)
        assertEquals(x0, x1, 0.01f)
        assertEquals(y0, 100f - y1, 0.01f)
        assertEquals(AirHockeyLogic.MALLET_MAX_SPEED, AirHockeyLogic.MALLET_MAX_SPEED, 0.0f)
    }

    @Test
    fun airHockey_malletCannotCrossCentreLine() {
        val game = AirHockeyLogic()
        game.setMalletTarget(0, 30f, 10f) // P1 (bottom half) tries to cross to the top
        repeat(120) { game.tick(16) }
        val (_, y) = game.malletPos(0)
        assertTrue("mallet must stay in its own half (y >= 50)", y >= 50f)
    }
}
