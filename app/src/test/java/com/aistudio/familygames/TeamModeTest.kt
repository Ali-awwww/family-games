package com.aistudio.familygames

import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.games.airhockey.AirHockeyLogic
import com.aistudio.familygames.games.football.FootballLogic
import com.aistudio.familygames.games.tanks.TanksLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * F2 regression (reviewer): 2v2 team mode (§4.3) was advertised but not
 * implemented — totalSlots() hardcoded football/air hockey to 2,
 * MainActivity discarded teamMode, TanksLogic had no team concept, and
 * AirHockeyLogic had only 2 mallets. These tests prove the mode end to
 * end at the logic layer: team grouping, shared team scores, no friendly
 * fire in tanks, and 4 mallets in air hockey.
 */
class TeamModeTest {

    // ---- Football 2v2 ----------------------------------------------------

    @Test
    fun football_teamOf_oppositeCorners() {
        val game = FootballLogic(4)
        assertEquals(0, game.teamOf(0))
        assertEquals(1, game.teamOf(1))
        assertEquals(0, game.teamOf(2))
        assertEquals(1, game.teamOf(3))
    }

    @Test
    fun football_2v2_teammatesShareGoalsPointsAndTrophy() {
        val game = FootballLogic(4)
        // P1 (team 1) and P3 (team 1) step out of the shooting lane.
        game.setTarget(1, 75f, 5f)
        game.setTarget(3, 80f, 5f)
        game.setTarget(2, 20f, 55f) // P2 (teammate) stays out of the lane
        // P0 first lines up at y = 30, then drives straight at the ball,
        // so the kick goes straight right into the goal mouth (20..40).
        game.setTarget(0, 20f, 30f)
        var guard = 0
        while (hypot(game.playerPos(0).first - 20f, game.playerPos(0).second - 30f) > 1f && guard++ < 500) game.tick(16)
        game.setTarget(0, 50f, 30f)
        guard = 0
        while (game.ballSpeed() < 1f && guard++ < 500) game.tick(16)
        assertTrue("P0 must strike the ball", game.ballSpeed() > 0f)
        // Let the ball fly and the match run out (team 0 leads 1–0).
        guard = 0
        while (!game.isFinished && guard++ < 5000) game.tick(16)
        assertTrue("match must finish", game.isFinished)
        val result = game.result!!
        assertTrue("team 0 must score", game.score(0) > 0)
        // Shared team score: teammates have identical raw scores.
        assertEquals(result.rawScores[0], result.rawScores[2])
        assertEquals(result.rawScores[1], result.rawScores[3])
        // Shared rank + tournament points: both teammates rank 1.
        assertEquals(1, result.ranks[0])
        assertEquals(1, result.ranks[2])
        assertEquals(result.tournamentPoints[0], result.tournamentPoints[2])
        assertTrue("winning team must outscore the losers", result.tournamentPoints[0] > result.tournamentPoints[1])
    }

    // ---- Tanks 2v2 --------------------------------------------------------

    @Test
    fun tanks_teamOf_oppositeCorners() {
        val game = TanksLogic(4, teamMode = true)
        assertEquals(0, game.teamOf(0))
        assertEquals(1, game.teamOf(1))
        assertEquals(0, game.teamOf(2))
        assertEquals(1, game.teamOf(3))
        assertEquals(6, game.teamLives(0))
        assertEquals(6, game.teamLives(1))
    }

    /**
     * Paired test: the same aimed shot at a stuck teammate damages it in
     * free-for-all but does nothing in team mode (§4.3: teammates never
     * damage each other).
     */
    @Test
    fun tanks_friendlyFire_blockedInTeamMode_allowedInFreeForAll() {
        assertEquals("FFA: the aimed shot must hit the teammate", 2, aimedShotAtTeammate(teamMode = false).lives)
        assertEquals("2v2: the aimed shot must NOT hurt the teammate", 3, aimedShotAtTeammate(teamMode = true).lives)
    }

    /** Aims P0's gun at P2 (stuck in its corner) and fires once. Returns P2's state. */
    private data class ShotOutcome(val lives: Int, val hitsByShooter: Int)

    private fun aimedShotAtTeammate(teamMode: Boolean): ShotOutcome {
        val game = TanksLogic(4, teamMode = teamMode)
        // Stick P2 in its corner (2, 98): rotate to face down-left, drift in.
        rotateTo(game, 2, 2.356f)
        var guard = 0
        while (hypot(game.tankPos(2).first - 2f, game.tankPos(2).second - 98f) > 1.5f && guard++ < 600) {
            game.tick(16)
        }
        assertTrue("P2 must reach its corner", guard < 600)
        // Aim P0 at the stuck P2 and fire once.
        aimAt(game, 0, 2)
        assertTrue("P0 must fire", game.fire(0))
        // Let the bullet fly (~2 s) and resolve.
        repeat(200) { game.tick(16) }
        return ShotOutcome(game.lives(2), game.hits(0))
    }

    /** Team result: one hit on an enemy breaks the tie, the match ends at
     * 60 s, and teammates share the team score, rank, and points (§4.3/§6). */
    @Test
    fun tanks_2v2_teamResultShared() {
        val game = TanksLogic(4, teamMode = true)
        // Stick P1 (enemy) in its corner (98, 2) and shoot it once.
        rotateTo(game, 1, -0.785f)
        var guard = 0
        while (hypot(game.tankPos(1).first - 98f, game.tankPos(1).second - 2f) > 1.5f && guard++ < 600) {
            game.tick(16)
        }
        assertTrue("P1 must reach its corner", guard < 600)
        aimAt(game, 0, 1)
        assertTrue(game.fire(0))
        repeat(200) { game.tick(16) }
        assertEquals("P0 must land the hit", 1, game.hits(0))
        assertEquals("P1 must lose a life", 2, game.lives(1))
        // Run the clock out: team 0 leads on lives, so no sudden death.
        guard = 0
        while (!game.isFinished && guard++ < 5000) game.tick(16)
        assertTrue("match must finish at 60 s", game.isFinished)
        val result = game.result!!
        assertEquals(result.rawScores[0], result.rawScores[2])
        assertEquals(result.rawScores[1], result.rawScores[3])
        assertEquals(1, result.ranks[0])
        assertEquals(1, result.ranks[2])
        assertEquals(result.tournamentPoints[0], result.tournamentPoints[2])
        assertTrue(result.tournamentPoints[0] > result.tournamentPoints[1])
    }

    // ---- Air hockey 2v2 ---------------------------------------------------

    @Test
    fun airHockey_2v2_fourMalletsTwoPerTeam() {
        val game = AirHockeyLogic(4)
        assertEquals(0, game.teamOf(0))
        assertEquals(1, game.teamOf(1))
        assertEquals(0, game.teamOf(2))
        assertEquals(1, game.teamOf(3))
        // Mallets start two per half: bottom P0/P2, top P1/P3.
        val (_, y0) = game.malletPos(0)
        val (_, y1) = game.malletPos(1)
        val (_, y2) = game.malletPos(2)
        val (_, y3) = game.malletPos(3)
        assertTrue(y0 >= 50f && y2 >= 50f)
        assertTrue(y1 <= 50f && y3 <= 50f)
        // A mallet cannot be dragged into the other team's half.
        game.setMalletTarget(2, 45f, 10f) // P2 (bottom) ordered to the top
        game.setMalletTarget(3, 45f, 90f) // P3 (top) ordered to the bottom
        repeat(120) { game.tick(16) }
        assertTrue("P2 must stay in its own half", game.malletPos(2).second >= 50f)
        assertTrue("P3 must stay in its own half", game.malletPos(3).second <= 50f)
    }

    @Test
    fun airHockey_2v2_teammatesShareGoalsAndPoints() {
        val game = AirHockeyLogic(4)
        // Phase 1: drag the bottom-left mallet (P0) up to midfield centre
        // (30, 75), directly below the puck's rest position (30, 50).
        game.setMalletTarget(0, 30f, 75f)
        var guard = 0
        while ((game.malletPos(0).second > 76f || game.malletPos(0).first !in 29f..31f) && guard++ < 2000) {
            game.tick(16)
        }
        // Phase 2: shove the mallet straight UP through the puck at
        // (30, 50), so the strike goes straight up the middle into the
        // top goal mouth (x 22–38, y 0) — a centred goal, not a miss.
        game.setMalletTarget(0, 30f, 40f)
        guard = 0
        while (!game.isFinished && guard++ < 6000) {
            game.tick(16)
        }
        assertTrue("match must finish (guard=$guard)", game.isFinished)
        val result = game.result!!
        assertTrue("someone scored", result.rawScores[0] > 0 || result.rawScores[1] > 0)
        assertEquals(result.rawScores[0], result.rawScores[2])
        assertEquals(result.rawScores[1], result.rawScores[3])
        assertEquals(result.tournamentPoints[0], result.tournamentPoints[2])
        assertEquals(result.tournamentPoints[1], result.tournamentPoints[3])
    }

    // ---- helpers ----------------------------------------------------------

    /** Normalised angle difference, in (-PI, PI]. */
    private fun angleDiff(a: Float, b: Float): Float {
        var d = a - b
        while (d > PI.toFloat()) d -= (2 * PI).toFloat()
        while (d <= -PI.toFloat()) d += (2 * PI).toFloat()
        return d
    }

    /**
     * Rotate [player] until it faces [angle] (within 0.02 rad). Rotation
     * is 2.6 rad/s, so a 16 ms tick steps 0.0416 rad — LARGER than the
     * 0.02 rad tolerance, which makes the angle oscillate ±~0.021 around
     * the target forever. 8 ms ticks step 0.0208 rad (< 2× tolerance), so
     * the loop converges; the residual ≤0.02 rad is ~1.5 units lateral at
     * 75 units, inside the 3.5-unit hit radius.
     */
    private fun rotateTo(game: TanksLogic, player: Int, angle: Float) {
        var guard = 0
        while (kotlin.math.abs(angleDiff(angle, game.tankAngle(player))) > 0.02f && guard++ < 600) {
            val diff = angleDiff(angle, game.tankAngle(player))
            game.setRotating(player, if (diff > 0f) 1 else -1)
            game.tick(8)
        }
        game.setRotating(player, 0)
        assertTrue("tank $player must face the target angle", guard < 600)
    }

    /** Rotate [shooter] until it faces [target]'s live position (8 ms ticks — see [rotateTo]). */
    private fun aimAt(game: TanksLogic, shooter: Int, target: Int) {
        var guard = 0
        while (guard++ < 600) {
            val (tx, ty) = game.tankPos(target)
            val (mx, my) = game.tankPos(shooter)
            val want = atan2(ty - my, tx - mx)
            val diff = angleDiff(want, game.tankAngle(shooter))
            if (kotlin.math.abs(diff) < 0.02f) {
                game.setRotating(shooter, 0)
                return
            }
            game.setRotating(shooter, if (diff > 0f) 1 else -1)
            game.tick(8)
        }
        game.setRotating(shooter, 0)
        throw AssertionError("shooter $shooter never aimed at target $target")
    }
}
