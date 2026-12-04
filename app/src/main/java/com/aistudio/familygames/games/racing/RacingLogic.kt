package com.aistudio.familygames.games.racing

import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.GameEngine
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult

/**
 * G3 bot lift decision, PURE (fix-round F4). The lift-off choice is made
 * ONCE per slick approach and LATCHED until the racer passes that slick.
 * The shipped view re-rolled the lift probability every frame (~21 rolls
 * per approach window), which compressed and inverted the spec curve —
 * reviewer-measured spin rates Easy 88% / Medium 3% / Hard 0% vs the
 * spec's ~60% / ~30% / ~10%. With one roll per encounter the spin rate
 * is 1 − lift probability, as specced (§5.2 G3: 40% / 70% / 90% lift).
 *
 * The approach window is the braking distance (see BOT_APPROACH_WINDOW):
 * a bot that lifts on entering it crosses the slick at ~165 units/s —
 * under SAFE_SPEED, still moving. A latched lift never brakes the racer
 * to a stop inside the window (the low-speed guard below), because a
 * stopped racer would never reach the slick and the race would soft-lock.
 */
class RacingBot(playerCount: Int) {
    private val liftLap = IntArray(playerCount) { -1 }
    private val liftFrac = IntArray(playerCount) { -1 }
    private val liftDecision = BooleanArray(playerCount)

    /**
     * Should this racer hold the accelerate button this frame?
     * [distanceLaps] is the racer's distance in laps (see
     * [RacingLogic.distance]), [speed] its current speed. Near a slick the
     * latched decision rules; away from every slick the racer always holds.
     */
    fun holding(
        player: Int,
        distanceLaps: Float,
        speed: Float,
        difficulty: BotDifficulty,
        random: java.util.Random
    ): Boolean {
        val posInLap = distanceLaps % 1f
        val lap = distanceLaps.toInt()
        for ((fracIdx, frac) in RacingLogic.SLICK_FRACTIONS.withIndex()) {
            val d = frac - posInLap
            if (d in 0.0f..RacingLogic.BOT_APPROACH_WINDOW) {
                if (liftLap[player] != lap || liftFrac[player] != fracIdx) {
                    liftLap[player] = lap
                    liftFrac[player] = fracIdx
                    liftDecision[player] =
                        random.nextDouble() < difficulty.slickLiftOffProbability
                }
                // Never brake to a full stop inside the window: a stopped
                // racer never reaches the slick. Below 40 units/s the bot
                // holds to keep moving (it is far too slow to spin anyway).
                if (liftDecision[player] && speed < 40f) return true
                return !liftDecision[player]
            }
        }
        return true
    }
}

/**
 * G3 Racing (SPEC §3). Pure Kotlin — no Android imports.
 * Top-down oval, 4 lanes, 3 laps. One button: hold = accelerate,
 * release = coast/brake. Steering is automatic along the lane; the skill
 * is speed control — 3 oil slicks per lap per lane (same fractions in
 * every lane, mirrored) spin you out for 0.7 s if hit above the safe speed.
 * Same lap distance and same top speed for every lane (verified by unit test).
 *
 * The match ends when every racer finishes, or 30 s after the first
 * finisher (grace for the rest to record their order; a racer that never
 * moves cannot stall the match forever).
 */
class RacingLogic(
    val playerCount: Int,
    private val random: java.util.Random = java.util.Random()
) : GameEngine {

    companion object {
        /** Lap length in arbitrary units (identical for every lane). */
        const val LAP_LENGTH = 1000f
        const val LAPS_TO_WIN = 3
        /** Top speed, units/second — identical for human and bot (§5.1). */
        const val TOP_SPEED = 240f
        const val ACCEL = 240f
        const val DECEL = 500f
        /** Crossing a slick at or below this speed is safe. */
        const val SAFE_SPEED = 180f
        const val SPIN_MS = 700L
        const val FINISH_GRACE_MS = 30_000L
        val SLICK_FRACTIONS = listOf(0.25f, 0.5f, 0.75f)
        /**
         * Bot approach window, as a fraction of a lap (0.03 = 30 units).
         * This is the braking distance: from TOP_SPEED 240, braking at
         * DECEL 500 reaches SAFE_SPEED 180 after ~25 units, so a bot that
         * lifts on entering the window crosses the slick at ~165 — slow
         * enough, still moving. A wider window (the shipped 0.08 = 80
         * units) brakes the racer to a FULL STOP inside the window, and a
         * latched lift then never releases: the race soft-locks.
         */
        const val BOT_APPROACH_WINDOW = 0.03f
    }

    private data class Racer(
        var distance: Float = 0f, // units travelled, 0 .. LAPS_TO_WIN * LAP_LENGTH
        var speed: Float = 0f,
        var holding: Boolean = false,
        var spinUntilMs: Long = 0L,
        var finishTimeMs: Long? = null
    )

    private val racers = List(playerCount) { Racer() }
    private var elapsedMs = 0L
    private var firstFinishMs: Long? = null

    /** Lap distance for a lane — identical for all lanes (§3 G3). */
    fun lapDistance(@Suppress("UNUSED_PARAMETER") player: Int): Float = LAP_LENGTH

    /** Slick positions as fractions of a lap — mirrored across lanes. */
    fun slickFractions(@Suppress("UNUSED_PARAMETER") player: Int): List<Float> = SLICK_FRACTIONS

    fun topSpeed(@Suppress("UNUSED_PARAMETER") player: Int): Float = TOP_SPEED

    /** Distance travelled in laps (0.0 .. 3.0). */
    fun distance(player: Int): Float = racers[player].distance / LAP_LENGTH

    fun speed(player: Int): Float = racers[player].speed

    fun isSpinning(player: Int): Boolean = elapsedMs < racers[player].spinUntilMs

    fun isFinished(player: Int): Boolean = racers[player].finishTimeMs != null

    fun setHolding(player: Int, holding: Boolean) {
        racers[player].holding = holding
    }

    override fun tick(dtMs: Long) {
        if (isFinished) return
        elapsedMs += dtMs
        val dt = dtMs / 1000f
        for (i in 0 until playerCount) {
            val r = racers[i]
            if (r.finishTimeMs != null) continue
            if (isSpinning(i)) {
                r.speed = 0f
            } else if (r.holding) {
                r.speed = minOf(TOP_SPEED, r.speed + ACCEL * dt)
            } else {
                r.speed = maxOf(0f, r.speed - DECEL * dt)
            }
            val before = r.distance
            r.distance += r.speed * dt
            // Slick check: crossing a slick boundary this tick above safe speed.
            val lap = (r.distance / LAP_LENGTH).toInt()
            for (frac in SLICK_FRACTIONS) {
                val slickPos = lap * LAP_LENGTH + frac * LAP_LENGTH
                if (before < slickPos && r.distance >= slickPos && r.speed > SAFE_SPEED) {
                    r.spinUntilMs = elapsedMs + SPIN_MS
                    break
                }
            }
            if (r.distance >= LAPS_TO_WIN * LAP_LENGTH) {
                r.distance = LAPS_TO_WIN * LAP_LENGTH
                r.finishTimeMs = elapsedMs
                if (firstFinishMs == null) firstFinishMs = elapsedMs
            }
        }
    }

    /** No frozen start (§5.1): every racer can act from frame 0. */
    override fun canAct(playerIndex: Int): Boolean = racers[playerIndex].finishTimeMs == null

    override val isFinished: Boolean
        get() {
            if (racers.all { it.finishTimeMs != null }) return true
            val first = firstFinishMs ?: return false
            return elapsedMs - first > FINISH_GRACE_MS
        }

    override val result: MatchResult?
        get() = if (!isFinished) null else {
            // Finishers rank by time (earlier = better); the rest rank by
            // distance travelled. Finisher scores always beat DNF scores.
            val scores = racers.map { r ->
                r.finishTimeMs?.let { 100_000 - it.toInt() } ?: r.distance.toInt()
            }
            MatchResult.fromScores(GameId.RACING, scores)
        }
}
