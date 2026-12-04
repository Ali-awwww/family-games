package com.aistudio.familygames.engine

/**
 * Fixed-timestep game-engine contract (SPEC §2, §8.1).
 * The Compose game loop drives [tick] from withFrameNanos; the simulation
 * itself is pure Kotlin. [dtMs] is clamped by the caller to avoid spiral
 * of death after a pause (max 50 ms per tick).
 *
 * withFrameNanos pattern (verified via Context7 at build time — see
 * BUILD-1.0.0.md): LaunchedEffect + withFrameNanos { frameTimeNanos -> ... }
 * from androidx.compose.runtime.
 */
interface GameEngine {
    /** Advance the simulation by [dtMs] milliseconds. */
    fun tick(dtMs: Long)

    /** True when this player may act right now (never false at t = 0 — §5.1). */
    fun canAct(playerIndex: Int): Boolean

    /** True when the match has ended. */
    val isFinished: Boolean

    /** Final result once [isFinished] is true, null before. */
    val result: MatchResult?
}
