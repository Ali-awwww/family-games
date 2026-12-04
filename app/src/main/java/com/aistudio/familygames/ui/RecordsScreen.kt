package com.aistudio.familygames.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp
import com.aistudio.familygames.R
import com.aistudio.familygames.data.GameRepository
import com.aistudio.familygames.data.RecordsStore

/**
 * Records screen (SPEC §6.3): per-game best raw score, wins, games played,
 * and tournament wins per player. Records only ever increase (§6.3).
 */
@Composable
fun RecordsScreen(
    recordsStore: RecordsStore,
    modifier: Modifier = Modifier
) {
    val records by recordsStore.records.collectAsState(initial = null)
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = stringResource(R.string.records),
            fontSize = scaledSp(24f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        val state = records
        if (state == null || GameRepository.games.all { state.played(it.id) == 0 }) {
            Text(
                text = stringResource(R.string.no_records_yet),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            )
            return@Column
        }
        for (game in GameRepository.games) {
            val played = state.played(game.id)
            if (played == 0) continue
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(
                    text = stringResource(game.nameRes),
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "${stringResource(R.string.best_score)}: ${state.bestScore(game.id)}",
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "${stringResource(R.string.wins)}: ${state.wins(game.id)}",
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "${stringResource(R.string.played)}: $played",
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        Text(
            text = stringResource(R.string.tournament_wins),
            fontSize = scaledSp(18f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        for (i in 0 until 4) {
            val wins = state.tournamentWins(i)
            if (wins == 0) continue
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    text = "P${i + 1}",
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "$wins",
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
    }
}
