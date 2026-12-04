package com.aistudio.familygames.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.aistudio.familygames.data.GameInfo
import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.GameId

/**
 * Player-count picker (SPEC §4.2): 1 / 2 / 3 / 4 players.
 * 1 player -> solo vs bots (difficulty picker, default Medium).
 * 2–3 players -> remaining slots filled by bots (toggleable «أضف بوتات»).
 * 4 players -> all human, no bots. Team mode 2v2 where supported (§4.3).
 */
@Composable
fun PlayerCountScreen(
    game: GameInfo,
    onStart: (playerCount: Int, bots: List<BotDifficulty?>, teamMode: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var humans by remember { mutableStateOf(2) }
    var addBots by remember { mutableStateOf(true) }
    var difficulty by remember { mutableStateOf(BotDifficulty.MEDIUM) }
    var teamMode by remember { mutableStateOf(false) }
    val isTwoPlayerGame = game.id in listOf(
        GameId.FOOTBALL, GameId.SUMO, GameId.AIR_HOCKEY, GameId.TIC_TAC_TOE
    )

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = stringResource(game.nameRes),
            fontSize = scaledSp(24f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(R.string.how_many_players),
            fontSize = scaledSp(20f),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            for (n in 1..4) {
                Button(
                    onClick = { humans = n },
                    modifier = Modifier.weight(1f, fill = false).padding(2.dp)
                ) {
                    Text(text = "$n")
                }
            }
        }
        if (humans < 4 && !isTwoPlayerGame) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.add_bots),
                    modifier = Modifier.weight(1f, fill = false)
                )
                Switch(checked = addBots, onCheckedChange = { addBots = it })
            }
        }
        Text(
            text = stringResource(R.string.difficulty),
            fontSize = scaledSp(18f),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            for (level in BotDifficulty.values()) {
                val label = when (level) {
                    BotDifficulty.EASY -> stringResource(R.string.easy)
                    BotDifficulty.MEDIUM -> stringResource(R.string.medium)
                    BotDifficulty.HARD -> stringResource(R.string.hard)
                }
                Button(
                    onClick = { difficulty = level },
                    modifier = Modifier.weight(1f, fill = false).padding(2.dp)
                ) {
                    Text(text = label)
                }
            }
        }
        if (game.supportsTeams && game.teamModeOptional && humans == 4) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.teams_mode),
                    modifier = Modifier.weight(1f, fill = false)
                )
                Switch(checked = teamMode, onCheckedChange = { teamMode = it })
            }
        }
        Button(
            onClick = {
                val slots = totalSlots(game.id, humans, addBots)
                val bots = (0 until slots).map { index ->
                    if (index < humans) null else difficulty
                }
                onStart(slots, bots, teamMode)
            },
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        ) {
            Text(text = stringResource(R.string.start))
        }
    }
}
