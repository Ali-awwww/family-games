package com.aistudio.familygames.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aistudio.familygames.engine.GameId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Records persistence (SPEC §6.3). DataStore Preferences, file
 * `familygames_records`; keys versioned `v1_*`. All merges go through
 * RecordsLogic: best = max, wins = count, a loss only adds "played".
 * Records survive app restart and update.
 */
val Context.recordsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "familygames_records"
)

class RecordsStore(private val context: Context) {

    val records: Flow<RecordsLogic.RecordState> =
        context.recordsDataStore.data.map { prefs ->
            RecordsLogic.RecordState(
                bests = GameId.values().associateWith { game ->
                    prefs[intPreferencesKey(RecordsLogic.keyForBest(game))] ?: 0
                },
                wins = GameId.values().associateWith { game ->
                    prefs[intPreferencesKey(RecordsLogic.keyForWins(game))] ?: 0
                },
                played = GameId.values().associateWith { game ->
                    prefs[intPreferencesKey(RecordsLogic.keyForPlayed(game))] ?: 0
                },
                tournamentWins = (0 until 4).associateWith { i ->
                    prefs[intPreferencesKey(RecordsLogic.keyForTournamentWins(i))] ?: 0
                },
                tournamentsPlayed = (0 until 4).associateWith { i ->
                    prefs[intPreferencesKey(RecordsLogic.keyForTournamentsPlayed(i))] ?: 0
                }
            )
        }

    suspend fun recordMatch(game: GameId, rawScore: Int, won: Boolean) {
        context.recordsDataStore.edit { prefs ->
            val bestKey = intPreferencesKey(RecordsLogic.keyForBest(game))
            val winsKey = intPreferencesKey(RecordsLogic.keyForWins(game))
            val playedKey = intPreferencesKey(RecordsLogic.keyForPlayed(game))
            prefs[bestKey] = RecordsLogic.mergeBest(prefs[bestKey] ?: 0, rawScore)
            prefs[winsKey] = (prefs[winsKey] ?: 0) + if (won) 1 else 0
            prefs[playedKey] = (prefs[playedKey] ?: 0) + 1
        }
    }

    suspend fun recordTournament(playerIndex: Int, won: Boolean) {
        context.recordsDataStore.edit { prefs ->
            val winsKey = intPreferencesKey(RecordsLogic.keyForTournamentWins(playerIndex))
            val playedKey = intPreferencesKey(RecordsLogic.keyForTournamentsPlayed(playerIndex))
            prefs[winsKey] = (prefs[winsKey] ?: 0) + if (won) 1 else 0
            prefs[playedKey] = (prefs[playedKey] ?: 0) + 1
        }
    }

    suspend fun resetAll() {
        context.recordsDataStore.edit { prefs -> prefs.clear() }
    }
}
