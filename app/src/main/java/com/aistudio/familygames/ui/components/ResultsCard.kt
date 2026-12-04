package com.aistudio.familygames.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp

/**
 * Per-game results card + tournament table row (SPEC §4.4, §7.4).
 * Shows the game's ranking, raw scores, and the running tournament table.
 * Tied players both get a trophy icon (§6.2) — never one trophy for two winners.
 * Text-wrap rules: every Text in a Row has weight; buttons drop below the
 * title (Column) instead of squeezing it.
 */
@Composable
fun ResultsCard(
    title: String,
    rows: List<ResultRow>,
    onNext: () -> Unit,
    nextLabel: String,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth().padding(12.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                fontSize = scaledSp(20f),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(
                        // Rank 1 gets a trophy (§6.2) — tied winners share
                        // rank 1, so BOTH teammates get one in 2v2 (§4.3).
                        text = "${row.rank}. ${row.playerName}" + if (row.rank == 1) " 🏆" else "",
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = row.detail,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "${row.points}",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            Button(
                onClick = onNext,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Text(text = nextLabel)
            }
        }
    }
}

data class ResultRow(
    val rank: Int,
    val playerName: String,
    /** Raw score detail (goals, hits, pellets, accuracy points). */
    val detail: String,
    val points: Int
)
