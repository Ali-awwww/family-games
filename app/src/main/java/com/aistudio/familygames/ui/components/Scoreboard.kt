package com.aistudio.familygames.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp
import com.aistudio.familygames.ui.theme.playerColor

/**
 * Live score display (SPEC §7.4): every Text in a Row carries weight,
 * no fixed widths on text containers, no mid-word breaks.
 */
@Composable
fun Scoreboard(
    scores: List<Int>,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.padding(horizontal = 8.dp)) {
        scores.forEachIndexed { index, score ->
            Row(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "P${index + 1}",
                    color = playerColor(index),
                    fontWeight = FontWeight.Bold,
                    fontSize = scaledSp(16f),
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "$score",
                    fontWeight = FontWeight.Bold,
                    fontSize = scaledSp(16f),
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
    }
}

/** One tournament-table row: rank, player name, points (weights, §7.4). */
@Composable
fun TournamentTableRow(
    rank: Int,
    playerName: String,
    points: Int,
    isTiedWinner: Boolean,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.padding(vertical = 4.dp, horizontal = 8.dp)) {
        Text(
            text = "$rank",
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = playerName + if (isTiedWinner) " 🏆" else "",
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = "$points",
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
