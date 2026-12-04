package com.aistudio.familygames.games.tanks

import com.aistudio.familygames.engine.GameEngine
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * G2 Tanks (SPEC §3). Pure Kotlin — no Android imports.
 * Square arena, 4–6 fixed block obstacles in a symmetric layout (identical
 * cover for every spawn corner). Controls: ROTATE (hold to turn) + FIRE (tap).
 * Movement is automatic slow forward drift. 3 lives each; a hit removes 1
 * life and respawns the tank at its own corner after 1 s invulnerable.
 * Most lives left at 60 s wins; tied on lives -> most hits; still tied ->
 * sudden-death (1 hit = out). Fire cooldown 0.8 s for human AND bot (§5.1).
 * 2v2 (§4.3, teamMode): P0+P2 vs P1+P3 — teammates never damage each
 * other, team lives/hits are shared, and the match ends when one TEAM is
 * eliminated (both teammates out) or time expires.
 */
class TanksLogic(val playerCount: Int, val teamMode: Boolean = false) : GameEngine {

    companion object {
        const val ARENA = 100f
        const val MATCH_MS = 60_000L
        const val FIRE_COOLDOWN_MS = 800L
        const val RESPAWN_MS = 1_000L
        const val DRIFT_SPEED = 6f
        const val ROT_SPEED = 2.6f // radians/second
        const val BULLET_SPEED = 45f
        const val START_LIVES = 3
        /** Symmetric obstacles: mirrored across both axes (same cover all corners). */
        val OBSTACLES: List<Pair<Float, Float>> = listOf(
            30f to 30f, 70f to 30f, 30f to 70f, 70f to 70f, 50f to 50f
        )
    }

    private data class Tank(
        val spawnX: Float, val spawnY: Float,
        var x: Float, var y: Float, var angle: Float,
        var lives: Int = START_LIVES, var hits: Int = 0,
        var lastFireMs: Long = -FIRE_COOLDOWN_MS,
        var invulnerableUntilMs: Long = 0L,
        var rotating: Int = 0 // -1 left, 0 none, +1 right
    )

    private data class Bullet(var x: Float, var y: Float, var vx: Float, var vy: Float, val owner: Int)

    private val tanks: List<Tank>
    private val bullets = mutableListOf<Bullet>()
    private var elapsedMs = 0L
    private var suddenDeath = false

    init {
        require(playerCount in 2..4)
        val spawns = listOf(
            Triple(10f, 10f, 0.785f),
            Triple(90f, 10f, 2.356f),
            Triple(10f, 90f, -0.785f),
            Triple(90f, 90f, -2.356f)
        )
        tanks = (0 until playerCount).map { i ->
            val (sx, sy, a) = spawns[i]
            Tank(sx, sy, sx, sy, a)
        }
    }

    val obstacles: List<Pair<Float, Float>> get() = OBSTACLES

    /** Team of a player: 0 = P0/P2, 1 = P1/P3 (§4.3, opposite corners). */
    fun teamOf(player: Int): Int = player % 2

    /** Shared team totals (2v2): a team's lives/hits are the sum of its tanks. */
    fun teamLives(team: Int): Int = tanks.indices.filter { teamOf(it) == team }.sumOf { tanks[it].lives }
    fun teamHits(team: Int): Int = tanks.indices.filter { teamOf(it) == team }.sumOf { tanks[it].hits }
    fun teamAlive(team: Int): Boolean = tanks.indices.any { teamOf(it) == team && tanks[it].lives > 0 }

    fun tankPos(player: Int): Pair<Float, Float> = tanks[player].x to tanks[player].y
    fun tankAngle(player: Int): Float = tanks[player].angle
    fun lives(player: Int): Int = tanks[player].lives
    fun hits(player: Int): Int = tanks[player].hits
    fun isAlive(player: Int): Boolean = tanks[player].lives > 0

    fun setRotating(player: Int, dir: Int) {
        tanks[player].rotating = dir.coerceIn(-1, 1)
    }

    /** Fire if the 0.8 s cooldown has elapsed. Returns false when on cooldown. */
    fun fire(player: Int): Boolean {
        val t = tanks[player]
        if (t.lives <= 0 || isFinished) return false
        if (elapsedMs - t.lastFireMs < FIRE_COOLDOWN_MS) return false
        if (elapsedMs < t.invulnerableUntilMs) return false
        t.lastFireMs = elapsedMs
        bullets += Bullet(
            t.x + cos(t.angle) * 3f, t.y + sin(t.angle) * 3f,
            cos(t.angle) * BULLET_SPEED, sin(t.angle) * BULLET_SPEED, player
        )
        return true
    }

    override fun tick(dtMs: Long) {
        if (isFinished) return
        elapsedMs += dtMs
        val dt = dtMs / 1000f
        for (t in tanks) {
            if (t.lives <= 0) continue
            if (t.rotating != 0) t.angle += t.rotating * ROT_SPEED * dt
            // Automatic slow forward drift.
            val nx = (t.x + cos(t.angle) * DRIFT_SPEED * dt).coerceIn(2f, ARENA - 2f)
            val ny = (t.y + sin(t.angle) * DRIFT_SPEED * dt).coerceIn(2f, ARENA - 2f)
            if (!hitsObstacle(nx, ny)) { t.x = nx; t.y = ny }
        }
        val deadBullets = mutableListOf<Bullet>()
        for (b in bullets) {
            b.x += b.vx * dt
            b.y += b.vy * dt
            if (b.x < 0f || b.x > ARENA || b.y < 0f || b.y > ARENA || hitsObstacle(b.x, b.y)) {
                deadBullets += b
                continue
            }
            for ((index, t) in tanks.withIndex()) {
                if (index == b.owner || t.lives <= 0) continue
                // 2v2: teammates never damage each other (§4.3).
                if (teamMode && teamOf(index) == teamOf(b.owner)) continue
                if (elapsedMs < t.invulnerableUntilMs) continue
                if (hypot(b.x - t.x, b.y - t.y) < 3.5f) {
                    tanks[b.owner].hits++
                    if (suddenDeath) {
                        t.lives = 0 // sudden death: 1 hit = out
                    } else {
                        t.lives--
                        if (t.lives > 0) {
                            t.x = t.spawnX; t.y = t.spawnY
                            t.invulnerableUntilMs = elapsedMs + RESPAWN_MS
                        }
                    }
                    deadBullets += b
                    break
                }
            }
        }
        bullets.removeAll(deadBullets)
        // Time: at 60 s, tie on lives AND hits -> sudden death.
        if (elapsedMs >= MATCH_MS && !suddenDeath) {
            if (teamMode) {
                // Teams tie: both alive, equal team lives, equal team hits.
                val bestLives = maxOf(teamLives(0), teamLives(1))
                val leaders = listOf(0, 1).filter { teamAlive(it) && teamLives(it) == bestLives }
                val bestHits = leaders.maxOfOrNull { teamHits(it) } ?: 0
                if (leaders.count { teamHits(it) == bestHits } > 1) suddenDeath = true
            } else {
                val alive = tanks.filter { it.lives > 0 }
                val bestLives = alive.maxOfOrNull { it.lives } ?: 0
                val leaders = alive.filter { it.lives == bestLives }
                val bestHits = leaders.maxOfOrNull { it.hits } ?: 0
                if (leaders.count { it.hits == bestHits } > 1) suddenDeath = true
            }
        }
    }

    private fun hitsObstacle(x: Float, y: Float): Boolean =
        OBSTACLES.any { (ox, oy) -> hypot(x - ox, y - oy) < 5f }

    override fun canAct(playerIndex: Int): Boolean = tanks[playerIndex].lives > 0 && !isFinished

    override val isFinished: Boolean
        get() {
            if (teamMode) {
                // 2v2: the match ends when one TEAM is eliminated (both
                // teammates out), not when a single tank dies.
                if (listOf(0, 1).count { teamAlive(it) } <= 1) return true
            } else {
                val alive = tanks.count { it.lives > 0 }
                if (alive <= 1) return true
            }
            if (elapsedMs >= MATCH_MS && !suddenDeath) return true
            return false
        }

    override val result: MatchResult?
        get() = if (!isFinished) null else {
            // Rank by lives, then hits (score encodes both: lives dominate).
            // 2v2: each player's raw score is their TEAM's score, so
            // teammates tie, share tournament points, and both get the
            // trophy (§4.3/§6).
            val scores = if (teamMode) {
                tanks.indices.map { teamLives(teamOf(it)) * 100 + teamHits(teamOf(it)) }
            } else {
                tanks.map { it.lives * 100 + it.hits }
            }
            MatchResult.fromScores(GameId.TANKS, scores)
        }
}
