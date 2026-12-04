package com.aistudio.familygames.data

import com.aistudio.familygames.engine.GameId

/**
 * Pure records merge rules (SPEC §6.3). The DataStore-backed RecordsStore
 * persists [RecordState] and delegates every merge to this object, so the
 * rules are unit-testable on the JVM without Android.
 *
 * Losing a round NEVER wipes earned progress: best = max, wins = count,
 * a loss only adds a "played" count. Keys are versioned `v1_*` so a future
 * migration (e.g. editable player names, §12 Q8) can read them.
 */
object RecordsLogic {

    data class RecordState(
        val bests: Map<GameId, Int> = emptyMap(),
        val wins: Map<GameId, Int> = emptyMap(),
        val played: Map<GameId, Int> = emptyMap(),
        val tournamentWins: Map<Int, Int> = emptyMap(),
        val tournamentsPlayed: Map<Int, Int> = emptyMap()
    ) {
        fun bestScore(game: GameId): Int = bests[game] ?: 0
        fun wins(game: GameId): Int = wins[game] ?: 0
        fun played(game: GameId): Int = played[game] ?: 0
        fun tournamentWins(playerIndex: Int): Int = tournamentWins[playerIndex] ?: 0
        fun tournamentsPlayed(playerIndex: Int): Int = tournamentsPlayed[playerIndex] ?: 0
    }

    fun empty(): RecordState = RecordState()

    fun mergeBest(oldBest: Int, newScore: Int): Int = maxOf(oldBest, newScore)

    fun recordMatch(state: RecordState, game: GameId, rawScore: Int, won: Boolean): RecordState =
        state.copy(
            bests = state.bests + (game to mergeBest(state.bestScore(game), rawScore)),
            wins = state.wins + (game to state.wins(game) + if (won) 1 else 0),
            played = state.played + (game to state.played(game) + 1)
        )

    fun recordTournament(state: RecordState, playerIndex: Int, won: Boolean): RecordState =
        state.copy(
            tournamentWins = state.tournamentWins +
                (playerIndex to state.tournamentWins(playerIndex) + if (won) 1 else 0),
            tournamentsPlayed = state.tournamentsPlayed +
                (playerIndex to state.tournamentsPlayed(playerIndex) + 1)
        )

    fun keyForBest(game: GameId): String = "v1_best_${game.name.lowercase()}"
    fun keyForWins(game: GameId): String = "v1_wins_${game.name.lowercase()}"
    fun keyForPlayed(game: GameId): String = "v1_played_${game.name.lowercase()}"
    fun keyForTournamentWins(playerIndex: Int): String = "v1_tournament_wins_p$playerIndex"
    fun keyForTournamentsPlayed(playerIndex: Int): String = "v1_tournaments_played_p$playerIndex"
}
