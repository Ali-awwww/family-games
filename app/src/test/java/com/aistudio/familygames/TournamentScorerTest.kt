package com.aistudio.familygames

import com.aistudio.familygames.engine.TournamentScorer
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * SPEC §6.1/§6.2 — rank points + explicit tie rule.
 * TDD: written FIRST (RED), implementation follows.
 */
class TournamentScorerTest {

    @Test
    fun rankPoints_fourPlayers() {
        assertEquals(4, TournamentScorer.rankPoints(playerCount = 4, rank = 1))
        assertEquals(3, TournamentScorer.rankPoints(playerCount = 4, rank = 2))
        assertEquals(2, TournamentScorer.rankPoints(playerCount = 4, rank = 3))
        assertEquals(1, TournamentScorer.rankPoints(playerCount = 4, rank = 4))
    }

    @Test
    fun rankPoints_threePlayers() {
        assertEquals(3, TournamentScorer.rankPoints(playerCount = 3, rank = 1))
        assertEquals(2, TournamentScorer.rankPoints(playerCount = 3, rank = 2))
        assertEquals(1, TournamentScorer.rankPoints(playerCount = 3, rank = 3))
    }

    @Test
    fun rankPoints_twoPlayers() {
        assertEquals(2, TournamentScorer.rankPoints(playerCount = 2, rank = 1))
        assertEquals(1, TournamentScorer.rankPoints(playerCount = 2, rank = 2))
    }

    @Test
    fun ranksFromScores_noTies() {
        // scores per player index -> ranks (1-based, competition ranking)
        assertEquals(listOf(1, 2, 3, 4), TournamentScorer.ranksFromScores(listOf(10, 7, 5, 2)))
        assertEquals(listOf(4, 3, 2, 1), TournamentScorer.ranksFromScores(listOf(2, 5, 7, 10)))
    }

    @Test
    fun ranksFromScores_withTie_skipsNextRank() {
        assertEquals(listOf(1, 1, 3, 4), TournamentScorer.ranksFromScores(listOf(10, 10, 5, 2)))
        assertEquals(listOf(1, 2, 2, 4), TournamentScorer.ranksFromScores(listOf(9, 6, 6, 1)))
    }

    @Test
    fun points_twoTiedForFirst_fourPlayers_shareAverageRoundedDown() {
        // SPEC §6.2 example: places 1+2 = 4+3 = 7 shared -> 3 each (7/2 = 3.5 -> 3)
        val ranks = listOf(1, 1, 3, 4)
        assertEquals(listOf(3, 3, 2, 1), TournamentScorer.pointsForRanks(ranks))
    }

    @Test
    fun points_threeWayTie_fourPlayers() {
        // places 1,2,3 = 4+3+2 = 9 shared -> 3 each (9/3 = 3)
        val ranks = listOf(1, 1, 1, 4)
        assertEquals(listOf(3, 3, 3, 1), TournamentScorer.pointsForRanks(ranks))
    }

    @Test
    fun points_fullTie_fourPlayers() {
        // places 1..4 = 4+3+2+1 = 10 shared -> 2 each (10/4 = 2.5 -> 2)
        val ranks = listOf(1, 1, 1, 1)
        assertEquals(listOf(2, 2, 2, 2), TournamentScorer.pointsForRanks(ranks))
    }

    @Test
    fun points_twoWayTieForSecond_threePlayers() {
        // places 2,3 = 2+1 = 3 shared -> 1 each (3/2 = 1.5 -> 1), min 1
        val ranks = listOf(1, 2, 2)
        assertEquals(listOf(3, 1, 1), TournamentScorer.pointsForRanks(ranks))
    }

    @Test
    fun points_fullTie_threePlayers() {
        // places 1,2,3 = 3+2+1 = 6 shared -> 2 each
        assertEquals(listOf(2, 2, 2), TournamentScorer.pointsForRanks(listOf(1, 1, 1)))
    }

    @Test
    fun points_twoPlayerDraw_bothGetTwo() {
        // SPEC §6.2: drawn 2-player match -> loser's points + 1 bonus each = 2 each
        assertEquals(listOf(2, 2), TournamentScorer.pointsForRanks(listOf(1, 1)))
    }

    @Test
    fun points_twoPlayerClearWin() {
        assertEquals(listOf(2, 1), TournamentScorer.pointsForRanks(listOf(1, 2)))
    }

    @Test
    fun points_neverBelowOne() {
        // Even the worst tie still scores at least 1 point per player.
        val points = TournamentScorer.pointsForRanks(listOf(1, 1, 1, 1))
        for (p in points) assertEquals(true, p >= 1)
    }

    @Test
    fun pointsFromScores_endToEnd() {
        // Raw scores -> ranks -> tournament points in one call.
        assertEquals(listOf(4, 3, 2, 1), TournamentScorer.pointsFromScores(listOf(30, 20, 10, 0)))
        assertEquals(listOf(3, 3, 2, 1), TournamentScorer.pointsFromScores(listOf(20, 20, 10, 0)))
    }
}
