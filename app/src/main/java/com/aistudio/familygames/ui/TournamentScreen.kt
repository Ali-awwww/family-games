package com.aistudio.familygames.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp
import com.aistudio.familygames.R
import com.aistudio.familygames.audio.SoundEngine
import com.aistudio.familygames.data.GameRepository
import com.aistudio.familygames.data.RecordsStore
import com.aistudio.familygames.data.SettingsStore
import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult
import com.aistudio.familygames.ui.components.ResultRow
import com.aistudio.familygames.ui.components.ResultsCard
import kotlinx.coroutines.launch

/**
 * Tournament / cup mode (SPEC §4.4, §6).
 * Setup: 2–4 players, number of games (3/5/8), games (default all 8 in
 * random order). Games run back-to-back; after each game a results card
 * shows that game's ranking and the running table. «التالي» advances —
 * never auto-advance. Overall winner: most tournament points.
 * Abandoning mid-way saves partial points as an unfinished tournament
 * record (never deleted, §6.3).
 */
private enum class TournamentPhase { SETUP, PLAYING, GAME_RESULTS, WINNER }

@Composable
fun TournamentScreen(
    sound: SoundEngine,
    settingsStore: SettingsStore,
    recordsStore: RecordsStore,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(TournamentPhase.SETUP) }
    var playerCount by remember { mutableStateOf(2) }
    var gameCount by remember { mutableStateOf(3) }
    var queue by remember { mutableStateOf<List<GameId>>(emptyList()) }
    var currentIndex by remember { mutableStateOf(0) }
    var table by remember { mutableStateOf(IntArray(4)) }
    var lastResult by remember { mutableStateOf<MatchResult?>(null) }
    var lastIndexMap by remember { mutableStateOf<List<Int>?>(null) }
    var difficulty by remember { mutableStateOf(BotDifficulty.MEDIUM) }

    fun startTournament() {
        val all = GameRepository.games.map { it.id }.shuffled()
        queue = all.take(gameCount)
        currentIndex = 0
        table = IntArray(4)
        phase = TournamentPhase.PLAYING
    }

    fun onGameFinished(result: MatchResult, indexMap: List<Int>? = null) {
        lastResult = result
        lastIndexMap = indexMap
        val updated = table.copyOf()
        val map = indexMap ?: (0 until result.tournamentPoints.size).toList()
        result.tournamentPoints.forEachIndexed { i, pts -> updated[map[i]] += pts }
        table = updated
        phase = TournamentPhase.GAME_RESULTS
    }

    fun nextGame() {
        if (currentIndex + 1 >= queue.size) {
            phase = TournamentPhase.WINNER
            scope.launch {
                val best = table.take(playerCount).max()
                (0 until playerCount).forEach { i ->
                    recordsStore.recordTournament(i, table[i] == best)
                }
            }
        } else {
            currentIndex++
            phase = TournamentPhase.PLAYING
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        when (phase) {
            TournamentPhase.SETUP -> {
                Text(
                    text = stringResource(R.string.tournament_setup),
                    fontSize = scaledSp(24f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.how_many_players),
                    fontSize = scaledSp(18f),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                )
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    for (n in 2..4) {
                        Button(
                            onClick = { playerCount = n },
                            modifier = Modifier.weight(1f, fill = false).padding(2.dp)
                        ) { Text(text = "$n") }
                    }
                }
                Text(
                    text = stringResource(R.string.number_of_games),
                    fontSize = scaledSp(18f),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                )
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    for (n in listOf(3, 5, 8)) {
                        Button(
                            onClick = { gameCount = n },
                            modifier = Modifier.weight(1f, fill = false).padding(2.dp)
                        ) { Text(text = "$n") }
                    }
                }
                Text(
                    text = stringResource(R.string.difficulty),
                    fontSize = scaledSp(18f),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                )
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    for (level in BotDifficulty.entries) {
                        val label = when (level) {
                            BotDifficulty.EASY -> stringResource(R.string.easy)
                            BotDifficulty.MEDIUM -> stringResource(R.string.medium)
                            BotDifficulty.HARD -> stringResource(R.string.hard)
                        }
                        Button(
                            onClick = { difficulty = level },
                            modifier = Modifier.weight(1f, fill = false).padding(2.dp)
                        ) { Text(text = label) }
                    }
                }
                Button(
                    onClick = { startTournament() },
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
                ) { Text(text = stringResource(R.string.start)) }
            }
            TournamentPhase.PLAYING -> {
                val gameId = queue[currentIndex]
                val game = GameRepository.byId(gameId)
                val slots = totalSlots(gameId, playerCount, true)
                // Rotating duel (SPEC §3 G7, coordinator decision): in a
                // 3–4 player tournament, tic-tac-toe is a duel between the
                // two LOWEST-ranked players; the others watch (0 points
                // this game). The duelists play as slots 0/1; their
                // points are mapped back to their table seats.
                val duelists: List<Int>? =
                    if (gameId == GameId.TIC_TAC_TOE && playerCount > 2) {
                        // Only real participants (indices < playerCount):
                        // the 4th seat of IntArray(4) is always 0 and must
                        // never be picked as a duelist.
                        (0 until playerCount).sortedBy { table[it] }.take(2)
                    } else null
                val duelCount = if (duelists != null) 2 else slots
                val effectiveBots: List<BotDifficulty?> = if (duelists != null) {
                    listOf(null, null)
                } else {
                    (0 until slots).map { if (it < playerCount) null else difficulty }
                }
                if (duelists != null) {
                    Text(
                        text = stringResource(R.string.duel) + ": P${duelists[0] + 1} × P${duelists[1] + 1}",
                        fontSize = scaledSp(18f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    )
                }
                GameScreen(
                    game = game,
                    playerCount = duelCount,
                    bots = effectiveBots,
                    sound = sound,
                    settingsStore = settingsStore,
                    recordsStore = recordsStore,
                    onExit = onExit,
                    onMatchFinished = { onGameFinished(it, duelists) }
                )
            }
            TournamentPhase.GAME_RESULTS -> {
                val r = lastResult
                if (r != null) {
                    Text(
                        text = stringResource(R.string.tournament_table),
                        fontSize = scaledSp(20f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ResultsCard(
                        title = stringResource(R.string.results),
                        rows = r.rawScores.indices.map { i ->
                            val tableIndex = lastIndexMap?.getOrNull(i) ?: i
                            ResultRow(
                                rank = r.ranks[i],
                                playerName = "P${tableIndex + 1}",
                                detail = "${r.rawScores[i]}",
                                points = table.getOrElse(tableIndex) { 0 }
                            )
                        },
                        onNext = { nextGame() },
                        nextLabel = stringResource(R.string.next)
                    )
                    Button(
                        onClick = {
                            // Abandon: partial points are saved, not deleted (§6.3).
                            scope.launch {
                                val best = table.take(playerCount).max()
                                (0 until playerCount).forEach { i ->
                                    recordsStore.recordTournament(i, table[i] == best)
                                }
                            }
                            onExit()
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) { Text(text = stringResource(R.string.end_tournament)) }
                }
            }
            TournamentPhase.WINNER -> {
                val best = table.take(playerCount).max()
                val winners = (0 until playerCount).filter { table[it] == best }
                Text(
                    text = stringResource(R.string.tournament_winner) +
                        ": " + winners.joinToString(", ") { "P${it + 1}" } + " 🏆",
                    fontSize = scaledSp(22f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )
                for (i in 0 until playerCount) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(
                            text = "P${i + 1}",
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "${table[i]}",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
                Button(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                ) { Text(text = stringResource(R.string.back_home)) }
            }
        }
    }
}
