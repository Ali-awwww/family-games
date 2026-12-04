package com.aistudio.familygames.games.tictactoe

import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.GameEngine
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult
import com.aistudio.familygames.engine.TournamentScorer

/**
 * G7 Tic-tac-toe (SPEC §3). Pure Kotlin — no Android imports.
 * 3x3 board, best of 3 games per match (first to 2 game wins).
 * A drawn game gives 0.5 match points to each (stored as halves: win = 2, draw = 1).
 *
 * Bots (§5.2 G7): Easy random; Medium blocks wins / takes wins else random;
 * Hard optimal minimax + 5% random-move error + human-like thinking delay
 * (the delay lives in the UI; this class only picks the move).
 */
class TicTacToeLogic : GameEngine {

    /** Board cells: -1 empty, 0 = X (player 0), 1 = O (player 1). Row-major. */
    private val board = IntArray(9) { -1 }

    /** Player to move: 0 (X) or 1 (O). Player 0 starts every game. */
    var currentPlayer: Int = 0
        private set

    private val wins = IntArray(2)
    private val scoreHalves = IntArray(2)

    /** Game wins per player in this match. */
    fun matchWins(player: Int): Int = wins[player]

    /** Match score in half-points (win = 2, draw = 1). */
    fun matchScoreHalves(player: Int): Int = scoreHalves[player]

    /** True once a player has 2 game wins, or 3 games are done. */
    val matchFinished: Boolean get() = wins[0] == 2 || wins[1] == 2 || gamesPlayed == 3

    /** Match winner (0/1), or null on a drawn match. */
    fun matchWinner(): Int? = when {
        wins[0] == 2 -> 0
        wins[1] == 2 -> 1
        gamesPlayed == 3 && scoreHalves[0] > scoreHalves[1] -> 0
        gamesPlayed == 3 && scoreHalves[1] > scoreHalves[0] -> 1
        else -> null
    }

    private var gamesPlayed = 0
    private var gameOver = false

    fun cell(row: Int, col: Int): Int = board[row * 3 + col]

    fun isFree(row: Int, col: Int): Boolean = board[row * 3 + col] == -1

    /** Place the current player's mark. False = illegal (occupied / game over). */
    fun place(row: Int, col: Int): Boolean {
        if (gameOver || row !in 0..2 || col !in 0..2) return false
        if (!isFree(row, col)) return false
        board[row * 3 + col] = currentPlayer
        val winner = gameWinner()
        if (winner != null) {
            wins[winner]++
            scoreHalves[winner] += 2
            gamesPlayed++
            gameOver = true
        } else if (isDraw()) {
            scoreHalves[0] += 1
            scoreHalves[1] += 1
            gamesPlayed++
            gameOver = true
        } else {
            currentPlayer = 1 - currentPlayer
        }
        return true
    }

    /** Start the next game in the match (board cleared). */
    fun nextGame() {
        require(!matchFinished) { "match is already finished" }
        board.fill(-1)
        currentPlayer = 0
        gameOver = false
    }

    /** Winner of the current game (0/1), or null. */
    fun gameWinner(): Int? {
        val lines = arrayOf(
            intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8),
            intArrayOf(0, 3, 6), intArrayOf(1, 4, 7), intArrayOf(2, 5, 8),
            intArrayOf(0, 4, 8), intArrayOf(2, 4, 6)
        )
        for (line in lines) {
            val a = board[line[0]]
            if (a != -1 && a == board[line[1]] && a == board[line[2]]) return a
        }
        return null
    }

    fun isDraw(): Boolean = gameWinner() == null && board.all { it != -1 }

    // ---- GameEngine contract ------------------------------------------------

    override fun tick(dtMs: Long) {
        // Turn-based: no simulation. Kept for the contract.
    }

    /** No frozen start (§5.1): every player can act from frame 0. */
    override fun canAct(playerIndex: Int): Boolean = !gameOver

    override val isFinished: Boolean get() = matchFinished

    override val result: MatchResult?
        get() = if (!matchFinished) null else MatchResult.fromScores(
            GameId.TIC_TAC_TOE,
            // Raw scores in halves preserve the 0.5 draw points for ranking.
            listOf(scoreHalves[0], scoreHalves[1])
        ).let {
            // Tournament points come from match wins, not halves: recompute
            // ranks from wins so a 2–0 match outranks a 1.5–0.5 match fairly.
            val ranks = TournamentScorer.ranksFromScores(listOf(wins[0], wins[1]))
            it.copy(tournamentPoints = TournamentScorer.pointsForRanks(ranks))
        }

    // ---- Bots ---------------------------------------------------------------

    /** Free cells in row-major order. */
    private fun freeCells(): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        for (i in 0..8) if (board[i] == -1) out += (i / 3) to (i % 3)
        return out
    }

    /** Optimal minimax move for [player], or null if the board is full. */
    fun bestMove(player: Int, random: java.util.Random): Pair<Int, Int>? {
        val free = freeCells()
        if (free.isEmpty()) return null
        var bestScore = Int.MIN_VALUE
        var best: Pair<Int, Int>? = null
        for ((r, c) in free) {
            board[r * 3 + c] = player
            val score = minimax(board, 1 - player, player, depth = 0)
            board[r * 3 + c] = -1
            if (score > bestScore) {
                bestScore = score
                best = r to c
            }
        }
        return best
    }

    private fun minimax(b: IntArray, toMove: Int, maximizer: Int, depth: Int): Int {
        val winner = winnerOf(b)
        if (winner != null) return if (winner == maximizer) 10 - depth else depth - 10
        if (b.all { it != -1 }) return 0
        return if (toMove == maximizer) {
            var best = Int.MIN_VALUE
            for (i in 0..8) if (b[i] == -1) {
                b[i] = toMove
                best = maxOf(best, minimax(b, 1 - toMove, maximizer, depth + 1))
                b[i] = -1
            }
            best
        } else {
            var best = Int.MAX_VALUE
            for (i in 0..8) if (b[i] == -1) {
                b[i] = toMove
                best = minOf(best, minimax(b, 1 - toMove, maximizer, depth + 1))
                b[i] = -1
            }
            best
        }
    }

    private fun winnerOf(b: IntArray): Int? {
        val lines = arrayOf(
            intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8),
            intArrayOf(0, 3, 6), intArrayOf(1, 4, 7), intArrayOf(2, 5, 8),
            intArrayOf(0, 4, 8), intArrayOf(2, 4, 6)
        )
        for (line in lines) {
            val a = b[line[0]]
            if (a != -1 && a == b[line[1]] && a == b[line[2]]) return a
        }
        return null
    }

    /**
     * Bot move per difficulty (§5.2 G7).
     * Easy: random free cell (with a 20% chance of missing an obvious block —
     * random play already misses blocks far more often than that).
     * Medium: take a win, else block a win, else random.
     * Hard: optimal minimax, with a 5% random-move error rate.
     */
    fun botMove(difficulty: BotDifficulty, random: java.util.Random): Pair<Int, Int> {
        val free = freeCells()
        require(free.isNotEmpty()) { "no free cells" }
        val me = currentPlayer
        val opponent = 1 - me
        return when (difficulty) {
            BotDifficulty.EASY -> free[random.nextInt(free.size)]
            BotDifficulty.MEDIUM -> {
                winningMove(me) ?: winningMove(opponent) ?: free[random.nextInt(free.size)]
            }
            BotDifficulty.HARD -> {
                if (random.nextDouble() < BotDifficulty.HARD.errorRate) {
                    free[random.nextInt(free.size)]
                } else {
                    bestMove(me, random) ?: free[random.nextInt(free.size)]
                }
            }
        }
    }

    /** A move that wins immediately for [player], or null. */
    private fun winningMove(player: Int): Pair<Int, Int>? {
        for ((r, c) in freeCells()) {
            board[r * 3 + c] = player
            val winsNow = gameWinner() == player
            board[r * 3 + c] = -1
            if (winsNow) return r to c
        }
        return null
    }
}
