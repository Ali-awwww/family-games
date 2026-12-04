package com.aistudio.familygames.engine

/**
 * Scoring contract (SPEC §6). Pure Kotlin, single implementation of the
 * rank -> points + tie rule used by every game and the tournament.
 *
 * Rank points: 4 players 1st=4, 2nd=3, 3rd=2, 4th=1; 3 players 3/2/1;
 * 2 players winner=2, loser=1. Everyone scores every game — last place
 * still gets 1 point, so nobody is ever "wiped out".
 *
 * Ties (§6.2): tied players share the average of the places they occupy,
 * rounded DOWN to the nearest whole point, minimum 1. Both tied players
 * get a trophy icon (handled by the UI from the shared rank).
 * Exception, explicit in §6.2: a drawn 2-player match gives BOTH players
 * the loser's points + 1 bonus = 2 points each.
 */
object TournamentScorer {

    /** Tournament points for a single (untied) rank in a match of [playerCount]. */
    fun rankPoints(playerCount: Int, rank: Int): Int {
        require(playerCount in 2..4) { "playerCount must be 2..4, was $playerCount" }
        require(rank in 1..playerCount) { "rank must be 1..$playerCount, was $rank" }
        // Points descend from playerCount: 1st = playerCount, last = 1.
        return playerCount - rank + 1
    }

    /**
     * Competition ranking ("1, 1, 3, 4"): equal scores share a rank, and the
     * next rank skips the tied places. Input: raw score per player index.
     * Output: rank (1-based) per player index.
     */
    fun ranksFromScores(scores: List<Int>): List<Int> {
        require(scores.size in 2..4) { "scores must have 2..4 players, was ${scores.size}" }
        val sortedDesc = scores.sortedDescending()
        return scores.map { score ->
            sortedDesc.indexOf(score) + 1
        }
    }

    /**
     * Tournament points per player index from ranks (1-based, ties share a
     * rank as produced by [ranksFromScores]).
     */
    fun pointsForRanks(ranks: List<Int>): List<Int> {
        val playerCount = ranks.size
        require(playerCount in 2..4) { "ranks must have 2..4 players, was $playerCount" }
        // SPEC §6.2 explicit 2-player draw rule: both get 2 points.
        if (playerCount == 2 && ranks.all { it == 1 }) return listOf(2, 2)
        return ranks.map { rank ->
            // How many players share this rank?
            val tiedCount = ranks.count { it == rank }
            if (tiedCount == 1) {
                rankPoints(playerCount, rank)
            } else {
                // The tied group occupies places rank .. rank + tiedCount - 1.
                val placeSum = (rank until rank + tiedCount).sumOf { place ->
                    rankPoints(playerCount, place)
                }
                maxOf(1, placeSum / tiedCount) // average, rounded DOWN, minimum 1
            }
        }
    }

    /** Convenience: raw scores -> tournament points in one call. */
    fun pointsFromScores(scores: List<Int>): List<Int> =
        pointsForRanks(ranksFromScores(scores))
}
