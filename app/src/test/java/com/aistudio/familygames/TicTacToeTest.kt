package com.aistudio.familygames

import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.games.tictactoe.TicTacToeLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC §3 G7 — tic-tac-toe: win detection, draw, best-of-3, minimax + 5% error.
 * TDD: written FIRST (RED), implementation follows.
 */
class TicTacToeTest {

    @Test
    fun emptyBoard_noWinner_noDraw() {
        val game = TicTacToeLogic()
        assertFalse(game.isFinished)
        assertEquals(null, game.gameWinner())
        assertFalse(game.isDraw())
    }

    @Test
    fun win_row() {
        val game = TicTacToeLogic()
        game.place(0, 0); game.place(1, 0); game.place(0, 1); game.place(1, 1); game.place(0, 2)
        assertEquals(0, game.gameWinner())
        assertFalse(game.matchFinished) // one game won, match continues (best of 3)
    }

    @Test
    fun win_column() {
        val game = TicTacToeLogic()
        game.place(0, 0); game.place(0, 1); game.place(1, 0); game.place(1, 1); game.place(2, 0)
        assertEquals(0, game.gameWinner())
    }

    @Test
    fun win_diagonal() {
        val game = TicTacToeLogic()
        game.place(0, 0); game.place(0, 1); game.place(1, 1); game.place(0, 2); game.place(2, 2)
        assertEquals(0, game.gameWinner())
    }

    @Test
    fun win_secondPlayer() {
        val game = TicTacToeLogic()
        game.place(0, 0); game.place(1, 0); game.place(0, 1); game.place(1, 1); game.place(2, 2); game.place(1, 2)
        assertEquals(1, game.gameWinner())
    }

    @Test
    fun fullBoard_noWinner_isDraw() {
        val game = TicTacToeLogic()
        // X O X / X O O / O X X — classic draw, no three in a row.
        game.place(0, 0); game.place(0, 1); game.place(0, 2)
        game.place(1, 1); game.place(1, 0); game.place(1, 2)
        game.place(2, 1); game.place(2, 0); game.place(2, 2)
        assertTrue(game.isDraw())
        assertEquals(null, game.gameWinner())
        assertFalse(game.matchFinished) // one drawn game, match continues
    }

    @Test
    fun illegalMove_occupiedCell_rejected() {
        val game = TicTacToeLogic()
        assertTrue(game.place(0, 0))
        assertFalse(game.place(0, 0)) // occupied: shakes, does nothing (§3 G7)
        assertEquals(0, game.cell(0, 0))
    }

    @Test
    fun illegalMove_afterGameOver_rejected() {
        val game = TicTacToeLogic()
        game.place(0, 0); game.place(1, 0); game.place(0, 1); game.place(1, 1); game.place(0, 2)
        assertEquals(0, game.gameWinner())
        assertFalse(game.place(2, 2))
    }

    @Test
    fun turn_alternates() {
        val game = TicTacToeLogic()
        assertEquals(0, game.currentPlayer)
        game.place(0, 0)
        assertEquals(1, game.currentPlayer)
        game.place(1, 1)
        assertEquals(0, game.currentPlayer)
    }

    @Test
    fun bothPlayersCanActAtStart_first100ms() {
        // SPEC §5.1: no frozen start — every player can act within the first 100 ms.
        val game = TicTacToeLogic()
        assertTrue(game.canAct(0))
        assertTrue(game.canAct(1))
    }

    @Test
    fun bestOfThree_firstToTwoWinsMatch() {
        val game = TicTacToeLogic()
        // Game 1: X wins (top row).
        game.place(0, 0); game.place(1, 0); game.place(0, 1); game.place(1, 1); game.place(0, 2)
        assertEquals(1, game.matchWins(0))
        assertFalse(game.matchFinished)
        game.nextGame()
        // Game 2: X wins again (left column).
        game.place(0, 0); game.place(0, 1); game.place(1, 0); game.place(1, 1); game.place(2, 0)
        assertEquals(2, game.matchWins(0))
        assertTrue(game.matchFinished)
        assertEquals(0, game.matchWinner())
    }

    @Test
    fun drawnGame_halfPointEach() {
        val game = TicTacToeLogic()
        game.place(0, 0); game.place(0, 1); game.place(0, 2)
        game.place(1, 1); game.place(1, 0); game.place(1, 2)
        game.place(2, 1); game.place(2, 0); game.place(2, 2)
        assertTrue(game.isDraw())
        // SPEC §3 G7: a drawn game gives 0.5 match points to each (stored as halves: 1).
        assertEquals(1, game.matchScoreHalves(0))
        assertEquals(1, game.matchScoreHalves(1))
    }

    @Test
    fun minimax_takesImmediateWin() {
        val game = TicTacToeLogic()
        // X: (0,0),(0,1); O: (1,0),(1,1). X to win with (0,2).
        game.place(0, 0); game.place(1, 0); game.place(0, 1); game.place(1, 1)
        val move = game.bestMove(0, java.util.Random(1L))
        assertEquals(0 to 2, move)
    }

    @Test
    fun minimax_blocksOpponentWin() {
        val game = TicTacToeLogic()
        // O threatens (1,2): O has (1,0),(1,1). X must block at (1,2).
        game.place(0, 0); game.place(1, 0); game.place(2, 2); game.place(1, 1)
        val move = game.bestMove(0, java.util.Random(1L))
        assertEquals(1 to 2, move)
    }

    @Test
    fun hardBot_fivePercentError_canPlayRandomMove() {
        // A Random forced below the 5% threshold must take the error path:
        // the move is a free cell, but NOT the optimal winning move.
        val game = TicTacToeLogic()
        game.place(0, 0); game.place(1, 0); game.place(0, 1); game.place(1, 1)
        val rigged = object : java.util.Random() {
            override fun nextDouble(): Double = 0.01 // < 0.05 -> error path
            override fun nextInt(bound: Int): Int = 4 // picks centre (2,2 is free? no: (1,1) taken) -> (1,1) taken, so index 4 is occupied
        }
        // Centre (1,1) is occupied, so the error path must skip to another free cell.
        val move = game.botMove(BotDifficulty.HARD, rigged)
        assertTrue(game.isFree(move.first, move.second))
        assertFalse(move == (0 to 2)) // the winning move is NOT taken on the error path
    }

    @Test
    fun easyBot_playsRandomFreeCell() {
        val game = TicTacToeLogic()
        game.place(0, 0)
        val move = game.botMove(BotDifficulty.EASY, java.util.Random(7L))
        assertTrue(game.isFree(move.first, move.second))
    }
}
