package com.aistudio.familygames.games.airhockey

import com.aistudio.familygames.engine.GameEngine
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult
import kotlin.math.hypot
import kotlin.math.max

/**
 * G6 Air hockey (SPEC §3). Pure Kotlin — no Android imports.
 * Portrait table, goals top and bottom. Controls: drag your mallet with a
 * finger anywhere in your half (the genre-standard control). Mallet speed
 * is capped at the same value for human and bot; the mallet cannot cross
 * the centre line. 60 s; tie -> golden goal (max +30 s), then a draw.
 * 2v2 (§4.3): playerCount 4 = four mallets, two per team (P0/P2 defend
 * the bottom goal, P1/P3 the top); each team's goals are shared.
 */
class AirHockeyLogic(val playerCount: Int = 2) : GameEngine {

    init {
        require(playerCount == 2 || playerCount == 4)
    }

    companion object {
        const val TABLE_W = 60f
        const val TABLE_H = 100f
        const val MATCH_MS = 60_000L
        const val GOLDEN_GOAL_MS = 30_000L
        /** Mallet speed cap, units/second — identical for human and bot (§5.1). */
        const val MALLET_MAX_SPEED = 90f
        const val PUCK_FRICTION = 4f
        const val GOAL_X_MIN = 20f
        const val GOAL_X_MAX = 40f
    }

    private data class Mallet(var x: Float, var y: Float, var targetX: Float, var targetY: Float)

    // P0 defends the bottom goal (y = 100), P1 the top goal (y = 0).
    // 2v2: P0/P2 bottom (left/right), P1/P3 top (left/right).
    private val mallets = when (playerCount) {
        2 -> listOf(Mallet(30f, 75f, 30f, 75f), Mallet(30f, 25f, 30f, 25f))
        else -> listOf(
            Mallet(15f, 75f, 15f, 75f),
            Mallet(15f, 25f, 15f, 25f),
            Mallet(45f, 75f, 45f, 75f),
            Mallet(45f, 25f, 45f, 25f)
        )
    }
    private var puckX = TABLE_W / 2f
    private var puckY = TABLE_H / 2f
    private var puckVx = 0f
    private var puckVy = 0f
    private val goals = IntArray(2)
    private var elapsedMs = 0L
    private var goldenGoal = false

    /** Team of a player: 0 = P0/P2 (bottom goal), 1 = P1/P3 (top goal). */
    fun teamOf(player: Int): Int = player % 2

    fun malletPos(player: Int): Pair<Float, Float> = mallets[player].x to mallets[player].y
    fun puckPos(): Pair<Float, Float> = puckX to puckY
    /** Puck velocity, for tests / bot decisions (never NaN — see tick guard). */
    fun puckVelocity(): Pair<Float, Float> = puckVx to puckVy
    /** Goals of a TEAM (0 = bottom, 1 = top); teammates share the score. */
    fun score(team: Int): Int = goals[team]

    /** Drag target for a mallet; clamped to the player's own half. */
    fun setMalletTarget(player: Int, x: Float, y: Float) {
        val m = mallets[player]
        m.targetX = x.coerceIn(2f, TABLE_W - 2f)
        m.targetY = if (teamOf(player) == 0) y.coerceIn(TABLE_H / 2f, TABLE_H - 2f)
        else y.coerceIn(2f, TABLE_H / 2f)
    }

    private fun resetPuck() {
        puckX = TABLE_W / 2f; puckY = TABLE_H / 2f; puckVx = 0f; puckVy = 0f
    }

    override fun tick(dtMs: Long) {
        if (isFinished) return
        // D1 (QA): a zero/negative step must be a no-op. The game loop
        // coerces dt to [0, 50], so dt == 0 is reachable (first frame, two
        // frames in one ms); dividing the mallet movement by dt == 0 makes
        // the mallet velocity NaN and permanently poisons the puck.
        if (dtMs <= 0) return
        elapsedMs += dtMs
        val dt = dtMs / 1000f
        // Mallets chase their drag targets at the capped speed.
        for ((index, m) in mallets.withIndex()) {
            val dx = m.targetX - m.x
            val dy = m.targetY - m.y
            val dist = hypot(dx, dy)
            if (dist > 0.5f) {
                val step = minOf(dist, MALLET_MAX_SPEED * dt)
                val nx = m.x + dx / dist * step
                val ny = m.y + dy / dist * step
                // Mallet velocity (for the puck strike) from actual movement.
                val vx = (nx - m.x) / dt
                val vy = (ny - m.y) / dt
                m.x = nx; m.y = ny
                // Strike: puck in contact with a moving mallet is pushed away.
                if (hypot(puckX - m.x, puckY - m.y) < 5f) {
                    val px = puckX - m.x
                    val py = puckY - m.y
                    val len = hypot(px, py).takeIf { it > 0f } ?: 1f
                    puckVx = vx * 0.9f + px / len * 20f
                    puckVy = vy * 0.9f + py / len * 20f
                    puckX = m.x + px / len * 5.5f
                    puckY = m.y + py / len * 5.5f
                }
                @Suppress("UNUSED_VARIABLE")
                val unused = index
            }
        }
        // Puck physics + friction.
        puckX += puckVx * dt
        puckY += puckVy * dt
        val speed = hypot(puckVx, puckVy)
        if (speed > 0f) {
            val ns = max(0f, speed - PUCK_FRICTION * dt)
            puckVx = puckVx / speed * ns
            puckVy = puckVy / speed * ns
        }
        if (puckX < 0f) { puckX = 0f; puckVx = -puckVx }
        if (puckX > TABLE_W) { puckX = TABLE_W; puckVx = -puckVx }
        // Goals: top edge (y <= 0) = P0 scores; bottom edge (y >= 100) = P1 scores.
        if (puckY <= 0f && puckX in GOAL_X_MIN..GOAL_X_MAX) {
            goals[0]++
            if (goldenGoal) return
            resetPuck()
        } else if (puckY >= TABLE_H && puckX in GOAL_X_MIN..GOAL_X_MAX) {
            goals[1]++
            if (goldenGoal) return
            resetPuck()
        } else if (puckY < 0f) { puckY = 0f; puckVy = -puckVy }
        else if (puckY > TABLE_H) { puckY = TABLE_H; puckVy = -puckVy }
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
            // Raw scores per player = their team's goals (shared team score,
            // §4.3/§6: teammates tie and share tournament points + trophy).
            val scores = (0 until playerCount).map { goals[teamOf(it)] }
            MatchResult.fromScores(GameId.AIR_HOCKEY, scores)
        }
}
