package com.aistudio.familygames.games.sumo

import com.aistudio.familygames.engine.GameEngine
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * G4 Sumo (SPEC §3). Pure Kotlin — no Android imports.
 * Circular ring; push the opponent out. Controls: PUSH (tap — a shove with
 * a 0.35 s cooldown, so it is rhythm not mash-speed) and DODGE (tap to
 * sidestep, 1.2 s cooldown). A shove moves the opponent only if the pusher
 * is facing them and within range; a well-timed dodge makes a shove miss.
 * Best of 5 rounds (first to 3). A round ends when a player leaves the ring
 * or 20 s elapse (then the player nearer the centre wins the round).
 *
 * APPROACH (fix-round F1): the wrestlers drift toward each other while
 * apart. The shipped build had NO approach mechanic — starts 60 units
 * apart, PUSH_RANGE 14, nothing ever closed the distance, so zero shoves
 * could land and every round was decided by the timeout tie-break. Drift
 * is automatic, so PUSH/DODGE stay the only controls (one-touch simplicity
 * kept, no new button); it stops 6 units apart so wrestlers never overlap.
 */
class SumoLogic : GameEngine {

    companion object {
        const val CENTRE = 50f
        const val RING_RADIUS = 40f
        const val PUSH_COOLDOWN_MS = 350L
        const val DODGE_COOLDOWN_MS = 1200L
        const val PUSH_RANGE = 14f
        const val PUSH_FORCE = 8f
        const val DODGE_STEP = 6f
        const val ROUND_MS = 20_000L
        const val ROUNDS_TO_WIN = 3
        /** Approach drift, units/second per wrestler (12/s closing combined:
         * 60 -> 14 units in ~3.8 s, so shoves land well inside a 20 s round). */
        const val APPROACH_SPEED = 6f
        /** Drift stops this far apart (never overlap, never divide by zero). */
        const val APPROACH_MIN_DIST = 6f
    }

    private data class Wrestler(
        var x: Float, var y: Float,
        var facing: Float, // radians, toward the opponent
        var lastPushMs: Long = -PUSH_COOLDOWN_MS,
        var lastDodgeMs: Long = -DODGE_COOLDOWN_MS
    )

    private val wrestlers = listOf(
        Wrestler(CENTRE, CENTRE - 30f, Math.PI.toFloat() / 2f),
        Wrestler(CENTRE, CENTRE + 30f, -Math.PI.toFloat() / 2f)
    )
    private val roundWins = IntArray(2)
    private var roundElapsedMs = 0L
    private var elapsedMs = 0L
    private var round = 1

    fun playerPos(player: Int): Pair<Float, Float> = wrestlers[player].x to wrestlers[player].y
    fun roundWins(player: Int): Int = roundWins[player]
    fun currentRound(): Int = round

    /** Shove: moves the opponent only if facing them and within range. */
    fun push(player: Int): Boolean {
        val me = wrestlers[player]
        val foe = wrestlers[1 - player]
        if (elapsedMs - me.lastPushMs < PUSH_COOLDOWN_MS) return false
        me.lastPushMs = elapsedMs
        val dx = foe.x - me.x
        val dy = foe.y - me.y
        val dist = hypot(dx, dy)
        if (dist > PUSH_RANGE) return true // shove thrown, but out of range: no effect
        // Exactly overlapping: no direction to shove (unreachable while the
        // approach drift stops 6 units apart, but free to guard — QA note).
        if (dist == 0f) return true
        // Facing check: angle between facing and direction to foe < 60 degrees.
        val angleToFoe = atan2(dy, dx)
        var diff = Math.abs(angleToFoe - me.facing)
        if (diff > Math.PI) diff = (2 * Math.PI - diff).toFloat()
        if (diff > Math.PI / 3) return true // shove thrown, but not facing: no effect
        // A dodge at the right moment makes a shove miss: if the foe dodged
        // within the last 300 ms, the shove whiffs.
        if (elapsedMs - foe.lastDodgeMs < 300L) return true
        foe.x += dx / dist * PUSH_FORCE
        foe.y += dy / dist * PUSH_FORCE
        return true
    }

    /** Sidestep perpendicular to the facing direction. */
    fun dodge(player: Int): Boolean {
        val me = wrestlers[player]
        if (elapsedMs - me.lastDodgeMs < DODGE_COOLDOWN_MS) return false
        me.lastDodgeMs = elapsedMs
        val side = cos(me.facing + Math.PI.toFloat() / 2f)
        val up = sin(me.facing + Math.PI.toFloat() / 2f)
        me.x += side * DODGE_STEP
        me.y += up * DODGE_STEP
        return true
    }

    override fun tick(dtMs: Long) {
        if (isFinished) return
        elapsedMs += dtMs
        roundElapsedMs += dtMs
        val dt = dtMs / 1000f
        // Face each other continuously (wrestlers always face the opponent).
        for (i in 0..1) {
            val me = wrestlers[i]
            val foe = wrestlers[1 - i]
            me.facing = atan2(foe.y - me.y, foe.x - me.x)
        }
        // Approach (F1): drift toward each other while apart, stopping
        // APPROACH_MIN_DIST apart. Each moves at most APPROACH_SPEED * dt
        // and never past the midpoint gap, so the wrestlers cannot overlap
        // or overshoot each other.
        run {
            val a = wrestlers[0]
            val b = wrestlers[1]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val dist = hypot(dx, dy)
            if (dist > APPROACH_MIN_DIST && dt > 0f) {
                val each = minOf(APPROACH_SPEED * dt, (dist - APPROACH_MIN_DIST) / 2f)
                val ux = dx / dist
                val uy = dy / dist
                a.x += ux * each; a.y += uy * each
                b.x -= ux * each; b.y -= uy * each
            }
        }
        val d0 = hypot(wrestlers[0].x - CENTRE, wrestlers[0].y - CENTRE)
        val d1 = hypot(wrestlers[1].x - CENTRE, wrestlers[1].y - CENTRE)
        val roundWinner: Int? = when {
            d0 > RING_RADIUS && d1 > RING_RADIUS -> if (d0 < d1) 0 else 1 // both out: nearer centre wins
            d0 > RING_RADIUS -> 1
            d1 > RING_RADIUS -> 0
            roundElapsedMs >= ROUND_MS -> if (d0 < d1) 0 else 1 // time: nearer centre wins
            else -> null
        }
        if (roundWinner != null) {
            roundWins[roundWinner]++
            if (!isFinished) {
                round++
                roundElapsedMs = 0L
                wrestlers[0].x = CENTRE; wrestlers[0].y = CENTRE - 30f
                wrestlers[1].x = CENTRE; wrestlers[1].y = CENTRE + 30f
            }
        }
    }

    override fun canAct(playerIndex: Int): Boolean = !isFinished

    override val isFinished: Boolean get() = roundWins[0] == ROUNDS_TO_WIN || roundWins[1] == ROUNDS_TO_WIN

    override val result: MatchResult?
        get() = if (!isFinished) null else
            MatchResult.fromScores(GameId.SUMO, listOf(roundWins[0], roundWins[1]))
}
