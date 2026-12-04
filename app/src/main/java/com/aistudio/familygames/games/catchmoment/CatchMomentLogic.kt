package com.aistudio.familygames.games.catchmoment

import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.GameEngine
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * G8 Catch the Moment (SPEC §3). Pure Kotlin — no Android imports.
 * Precision timing, not speed: each player has a gauge; a marker sweeps
 * up and down; a golden zone sits at a different position on each player's
 * gauge each round (same zone SIZE for all). Tap to stop the marker:
 * centre = 100, zone edge = 10, outside = 0. Over 10 rounds the zone
 * SHRINKS (30% -> 8%) and the sweep quickens (1.2 s -> 0.55 s per sweep).
 * Tie after 10 rounds -> one sudden-death round with the smallest zone (5%);
 * if still tied, the tied players share the win (§6).
 *
 * Bots stop with a timing error per level (§5.2 G8) — they "see" the same
 * gauge a human sees (no hidden position data).
 */
class CatchMomentLogic(
    val playerCount: Int,
    private val random: java.util.Random = java.util.Random()
) : GameEngine {

    companion object {
        const val TOTAL_ROUNDS = 10
        const val ROUND_TIMEOUT_MS = 5_000L
        const val SUDDEN_DEATH_ZONE_SIZE = 0.05f
    }

    private data class PlayerState(
        var marker: Float = 0f,
        var direction: Int = 1, // +1 up, -1 down
        var zoneCenter: Float = 0.5f,
        var stopped: Boolean = false,
        var totalPoints: Int = 0,
        /** Bot target: marker position the bot aims to stop at (null = human). */
        var botTarget: Float? = null
    )

    private val players = List(playerCount) { PlayerState() }
    private val botDifficulties = arrayOfNulls<BotDifficulty>(playerCount)

    var currentRound: Int = 1
        private set
    private var roundElapsedMs = 0L
    private var suddenDeath = false
    private var finished = false

    init {
        require(playerCount in 2..4)
        startRound()
    }

    /** Zone size for a round: 30% (round 1) -> 8% (round 10), linear. */
    fun zoneSizeForRound(round: Int): Float {
        if (round > TOTAL_ROUNDS) return SUDDEN_DEATH_ZONE_SIZE
        return 0.30f - (round - 1) * (0.22f / 9f)
    }

    /** Sweep period for a round in ms: 1200 (round 1) -> 550 (round 10). */
    fun sweepPeriodMsForRound(round: Int): Long {
        if (round > TOTAL_ROUNDS) return 550L
        return 1200L - (round - 1) * 650L / 9L
    }

    val suddenDeathZoneSize: Float get() = SUDDEN_DEATH_ZONE_SIZE

    fun zoneCenter(player: Int): Float = players[player].zoneCenter
    fun zoneSize(player: Int): Float =
        if (suddenDeath) SUDDEN_DEATH_ZONE_SIZE else zoneSizeForRound(currentRound)

    fun marker(player: Int): Float = players[player].marker
    fun totalPoints(player: Int): Int = players[player].totalPoints
    fun hasStopped(player: Int): Boolean = players[player].stopped

    /** Mark a slot as bot-controlled with a difficulty (§5.2 G8). */
    fun setBot(player: Int, difficulty: BotDifficulty) {
        botDifficulties[player] = difficulty
        // (Re)aim at the current round's zone: setBot may run after the
        // round already started (Compose launch order is not guaranteed).
        val p = players[player]
        val error = (random.nextFloat() * 2f - 1f) * difficulty.catchMomentTimingError.toFloat()
        p.botTarget = (p.zoneCenter + error).coerceIn(0f, 1f)
    }

    private fun startRound() {
        val size = zoneSizeForRound(if (suddenDeath) TOTAL_ROUNDS + 1 else currentRound)
        for (i in 0 until playerCount) {
            val p = players[i]
            p.marker = 0f
            p.direction = 1
            p.stopped = false
            // Different position per player, same size for all (§3 G8).
            val half = size / 2f
            p.zoneCenter = half + random.nextFloat() * (1f - size)
            p.botTarget = botDifficulties[i]?.let { difficulty ->
                // Bot aims at the centre with a timing error per level.
                val error = (random.nextFloat() * 2f - 1f) * difficulty.catchMomentTimingError.toFloat()
                (p.zoneCenter + error).coerceIn(0f, 1f)
            }
        }
        roundElapsedMs = 0L
    }

    /**
     * Stop a player's marker and score the round (0–100).
     * Returns the points scored, or -1 if the player already stopped.
     */
    fun stop(player: Int): Int {
        val p = players[player]
        if (p.stopped || finished) return -1
        p.stopped = true
        val points = scoreFor(player)
        p.totalPoints += points
        if (players.all { it.stopped }) advanceRound()
        return points
    }

    /** Points for the current marker position (pure scoring, unit-tested). */
    fun scoreFor(player: Int): Int {
        val p = players[player]
        val size = zoneSize(player)
        val d = abs(p.marker - p.zoneCenter)
        if (d > size / 2f) return 0
        return (100 - 90 * (d / (size / 2f))).roundToInt().coerceIn(10, 100)
    }

    override fun tick(dtMs: Long) {
        if (finished) return
        roundElapsedMs += dtMs
        val period = sweepPeriodMsForRound(if (suddenDeath) TOTAL_ROUNDS + 1 else currentRound)
        for (i in 0 until playerCount) {
            val p = players[i]
            if (p.stopped) continue
            p.marker += p.direction * (dtMs.toFloat() / period.toFloat())
            if (p.marker >= 1f) { p.marker = 1f; p.direction = -1 }
            if (p.marker <= 0f) { p.marker = 0f; p.direction = 1 }
            // Bot: stop when the marker reaches its (imperfect) target.
            val target = p.botTarget
            if (target != null) {
                val reached = if (p.direction == 1) p.marker >= target else p.marker <= target
                if (reached) stop(i)
            }
        }
        if (roundElapsedMs >= ROUND_TIMEOUT_MS && players.any { !it.stopped }) {
            // Players who never tapped score 0 for the round (§3 G8).
            for (i in 0 until playerCount) if (!players[i].stopped) players[i].stopped = true
            advanceRound()
        }
    }

    private fun advanceRound() {
        if (suddenDeath) {
            finished = true
            return
        }
        if (currentRound >= TOTAL_ROUNDS) {
            // Tie for first after 10 rounds -> sudden death (§3 G8).
            val best = players.maxOf { it.totalPoints }
            val tied = players.count { it.totalPoints == best }
            if (tied > 1) {
                suddenDeath = true
                currentRound = TOTAL_ROUNDS + 1
                startRound()
            } else {
                finished = true
            }
            return
        }
        currentRound++
        startRound()
    }

    /** Test/debug helpers: place the zone and marker exactly. */
    fun setZoneForTest(player: Int, center: Float, size: Float) {
        players[player].zoneCenter = center
        // Size is driven by the round schedule; tests use rounds whose
        // scheduled size matches (round 1 = 0.30). Only centre is set here.
        require(size == zoneSizeForRound(currentRound)) {
            "test zone size must match the round schedule"
        }
    }

    fun setMarkerForTest(player: Int, pos: Float) {
        players[player].marker = pos
    }

    /** No frozen start (§5.1): every player can act from frame 0. */
    override fun canAct(playerIndex: Int): Boolean = !players[playerIndex].stopped && !finished

    override val isFinished: Boolean get() = finished

    override val result: MatchResult?
        get() = if (!finished) null else
            MatchResult.fromScores(GameId.CATCH_MOMENT, players.map { it.totalPoints })
}
