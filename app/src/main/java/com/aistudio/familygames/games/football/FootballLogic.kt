package com.aistudio.familygames.games.football

import com.aistudio.familygames.engine.GameEngine
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult
import kotlin.math.hypot
import kotlin.math.max

/**
 * G1 Football (SPEC §3). Pure Kotlin — no Android imports.
 * Top-down pitch, goals on the left/right edges. Controls (spec decision):
 * drag-to-move + auto-kick on contact — one gesture, no hidden second
 * control. The ball is kicked in the direction of the player's movement.
 * 60 s match; tie at full time -> golden goal (max +30 s), then a draw.
 * 2v2: P1+P3 vs P2+P4 (opposite corners team up).
 */
class FootballLogic(val playerCount: Int) : GameEngine {

    companion object {
        const val FIELD_W = 100f
        const val FIELD_H = 60f
        const val MATCH_MS = 60_000L
        const val GOLDEN_GOAL_MS = 30_000L
        const val PLAYER_SPEED = 28f // units/second — same for human and bot
        const val KICK_SPEED = 40f
        const val BALL_FRICTION = 5f // units/second^2
        const val GOAL_Y_MIN = 20f
        const val GOAL_Y_MAX = 40f
    }

    private data class Player(
        var x: Float, var y: Float,
        var targetX: Float, var targetY: Float,
        var lastDx: Float = 1f, var lastDy: Float = 0f
    )

    private val players: List<Player>
    private var ballX = FIELD_W / 2f
    private var ballY = FIELD_H / 2f
    private var ballVx = 0f
    private var ballVy = 0f
    private val goals = IntArray(2) // team goals: team 0 = players 0,2; team 1 = players 1,3
    private var elapsedMs = 0L
    private var goldenGoal = false

    init {
        require(playerCount == 2 || playerCount == 4)
        players = when (playerCount) {
            2 -> listOf(Player(25f, 30f, 25f, 30f, 1f, 0f), Player(75f, 30f, 75f, 30f, -1f, 0f))
            else -> listOf(
                Player(20f, 15f, 20f, 15f, 1f, 0f), // P1 goalkeeper zone
                Player(80f, 15f, 80f, 15f, -1f, 0f),
                Player(20f, 45f, 20f, 45f, 1f, 0f), // P3 up-field
                Player(80f, 45f, 80f, 45f, -1f, 0f)
            )
        }
    }

    /** Team of a player: 0 = P1/P3, 1 = P2/P4. */
    fun teamOf(player: Int): Int = player % 2

    fun playerPos(player: Int): Pair<Float, Float> = players[player].x to players[player].y
    fun ballPos(): Pair<Float, Float> = ballX to ballY
    fun ballSpeed(): Float = hypot(ballVx, ballVy)
    fun score(team: Int): Int = goals[team]
    fun isGoldenGoal(): Boolean = goldenGoal

    /** Drag target for a player (drag-to-move, SPEC §3 G1). */
    fun setTarget(player: Int, x: Float, y: Float) {
        val p = players[player]
        p.targetX = x.coerceIn(0f, FIELD_W)
        p.targetY = y.coerceIn(0f, FIELD_H)
    }

    private fun resetBall() {
        ballX = FIELD_W / 2f; ballY = FIELD_H / 2f; ballVx = 0f; ballVy = 0f
    }

    override fun tick(dtMs: Long) {
        if (isFinished) return
        elapsedMs += dtMs
        val dt = dtMs / 1000f
        // Players move toward their drag target.
        for (p in players) {
            val dx = p.targetX - p.x
            val dy = p.targetY - p.y
            val dist = hypot(dx, dy)
            if (dist > 0.5f) {
                val step = minOf(dist, PLAYER_SPEED * dt)
                val nx = p.x + dx / dist * step
                val ny = p.y + dy / dist * step
                p.lastDx = (nx - p.x).let { if (dist > 0f) dx / dist else it }
                p.lastDy = dy / dist
                p.x = nx; p.y = ny
            }
        }
        // Ball physics + friction.
        ballX += ballVx * dt
        ballY += ballVy * dt
        val speed = hypot(ballVx, ballVy)
        if (speed > 0f) {
            val ns = max(0f, speed - BALL_FRICTION * dt)
            ballVx = ballVx / speed * ns
            ballVy = ballVy / speed * ns
        }
        if (ballY < 0f) { ballY = 0f; ballVy = -ballVy }
        if (ballY > FIELD_H) { ballY = FIELD_H; ballVy = -ballVy }
        // Auto-kick on contact, in the direction of the player's movement.
        for ((index, p) in players.withIndex()) {
            if (hypot(ballX - p.x, ballY - p.y) < 3f) {
                val dirX = p.lastDx
                val dirY = p.lastDy
                val len = hypot(dirX, dirY).takeIf { it > 0f } ?: 1f
                ballVx = dirX / len * KICK_SPEED
                ballVy = dirY / len * KICK_SPEED
                // Nudge the ball out of the player so it is not kicked twice.
                ballX = p.x + dirX / len * 3.5f
                ballY = p.y + dirY / len * 3.5f
                break
            }
        }
        // Goals: left edge = team 1 scores, right edge = team 0 scores.
        if (ballX <= 0f && ballY in GOAL_Y_MIN..GOAL_Y_MAX) {
            goals[1]++
            if (goldenGoal) return
            resetBall()
        } else if (ballX >= FIELD_W && ballY in GOAL_Y_MIN..GOAL_Y_MAX) {
            goals[0]++
            if (goldenGoal) return
            resetBall()
        } else if (ballX < 0f) { ballX = 0f; ballVx = -ballVx }
        else if (ballX > FIELD_W) { ballX = FIELD_W; ballVx = -ballVx }
        // Time: golden goal after 60 s on a tie.
        if (!goldenGoal && elapsedMs >= MATCH_MS && goals[0] == goals[1]) goldenGoal = true
    }

    override fun canAct(playerIndex: Int): Boolean = !isFinished

    override val isFinished: Boolean
        get() {
            if (goldenGoal) return goals[0] != goals[1] || elapsedMs >= MATCH_MS + GOLDEN_GOAL_MS
            return elapsedMs >= MATCH_MS && goals[0] != goals[1]
        }

    override val result: MatchResult?
        get() = if (!isFinished) null else {
            // Raw scores per player = their team's goals (shared team score).
            val scores = (0 until playerCount).map { goals[teamOf(it)] }
            MatchResult.fromScores(GameId.FOOTBALL, scores)
        }
}
