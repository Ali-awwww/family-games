package com.aistudio.familygames.engine

/**
 * Shared state types for all 8 games (SPEC §8.1).
 * Pure Kotlin — no Android imports. Unit-testable on the JVM.
 */

/** The 8 launch games (SPEC §3). */
enum class GameId {
    FOOTBALL, TANKS, RACING, SUMO, SNAKE, AIR_HOCKEY, TIC_TAC_TOE, CATCH_MOMENT
}

/** One seat in a match: a human or a bot filling the slot. */
data class PlayerSlot(
    val index: Int, // 0-based: P1 = 0
    val isBot: Boolean = false,
    val difficulty: BotDifficulty = BotDifficulty.MEDIUM
) {
    /** Fixed default display name in v1 (SPEC §12 Q8 cut: name editing is v1.1). */
    val defaultName: String get() = "P${index + 1}"
    /** Fixed, distinct, colour-blind-safe colour per slot (SPEC §4.2). */
    val colorHex: String get() = PlayerColors.hexFor(index)
}

/** Player colours (SPEC §4.2). Same in every game, score display and table. */
object PlayerColors {
    const val P1_RED = "#D64545"
    const val P2_BLUE = "#2E7DD1"
    const val P3_GREEN = "#2E9E5B"
    const val P4_YELLOW = "#E0A800"

    fun hexFor(index: Int): String = when (index % 4) {
        0 -> P1_RED
        1 -> P2_BLUE
        2 -> P3_GREEN
        else -> P4_YELLOW
    }
}

/** A finished match: raw scores + ranks + tournament points, per player index. */
data class MatchResult(
    val gameId: GameId,
    val rawScores: List<Int>,
    val ranks: List<Int>,
    val tournamentPoints: List<Int>
) {
    companion object {
        fun fromScores(gameId: GameId, rawScores: List<Int>): MatchResult {
            val ranks = TournamentScorer.ranksFromScores(rawScores)
            return MatchResult(gameId, rawScores, ranks, TournamentScorer.pointsForRanks(ranks))
        }
    }
}

/** One row of a tournament table. */
data class Ranking(
    val playerIndex: Int,
    val rank: Int,
    val tournamentPoints: Int
)
