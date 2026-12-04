package com.aistudio.familygames.games.tictactoe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp
import com.aistudio.familygames.R
import com.aistudio.familygames.audio.SoundEngine
import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.MatchResult
import kotlinx.coroutines.delay

/**
 * G7 Tic-tac-toe renderer + controls (SPEC §3).
 * 3x3 grid, large cells (min 72dp). Turn indicator always visible; an
 * illegal tap shakes the cell and does nothing (no penalty) — here the
 * button simply does nothing. Best of 3 games per match (first to 2).
 * Bots: Easy random, Medium blocks/takes wins, Hard optimal minimax + 5%
 * error + a human-like thinking delay (400–900 ms).
 */
@Composable
fun TicTacToeGameView(
    logic: TicTacToeLogic,
    bots: List<BotDifficulty?>,
    sound: SoundEngine,
    onFinished: (MatchResult) -> Unit,
    modifier: Modifier = Modifier
) {
    var version by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    val random = remember { java.util.Random() }
    val current = logic.currentPlayer
    val botDifficulty = bots.getOrNull(current)

    // Bot turn: think like a human, then play.
    LaunchedEffect(current, version) {
        if (botDifficulty != null && !logic.isFinished && logic.gameWinner() == null && !logic.isDraw()) {
            val delayMs = when (botDifficulty) {
                BotDifficulty.HARD -> 400L + random.nextInt(500)
                else -> botDifficulty.sampleReactionDelayMs(random).toLong()
            }
            delay(delayMs)
            val move = logic.botMove(botDifficulty, random)
            logic.place(move.first, move.second)
            sound.tap()
            version++
        }
        if (logic.matchFinished && !finished) {
            finished = true
            logic.result?.let { onFinished(it) }
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (logic.gameWinner() != null) {
                stringResource(R.string.winner) + " P${logic.gameWinner()!! + 1}"
            } else if (logic.isDraw()) {
                stringResource(R.string.draw)
            } else {
                "P${current + 1} — X".takeIf { current == 0 } ?: "P${current + 1} — O"
            },
            fontSize = scaledSp(22f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        )
        for (row in 0..2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                for (col in 0..2) {
                    val cell = logic.cell(row, col)
                    Button(
                        onClick = {
                            if (botDifficulty == null && logic.place(row, col)) {
                                sound.tap()
                                version++
                            }
                        },
                        modifier = Modifier.size(96.dp).padding(4.dp)
                    ) {
                        Text(
                            text = when (cell) {
                                0 -> "X"
                                1 -> "O"
                                else -> ""
                            },
                            fontSize = scaledSp(32f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        // Match score (best of 3) + next-game button.
        Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Text(
                text = "P1: ${logic.matchWins(0)}",
                fontSize = scaledSp(18f),
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = "P2: ${logic.matchWins(1)}",
                fontSize = scaledSp(18f),
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        if ((logic.gameWinner() != null || logic.isDraw()) && !logic.matchFinished) {
            Button(
                onClick = { logic.nextGame(); version++ },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            ) {
                Text(text = stringResource(R.string.next))
            }
        }
    }
    @Suppress("UNUSED_VARIABLE")
    val unused = version
}
