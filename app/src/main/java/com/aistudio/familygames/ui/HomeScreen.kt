package com.aistudio.familygames.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp
import com.aistudio.familygames.R
import com.aistudio.familygames.audio.SoundEngine
import com.aistudio.familygames.data.GameIcon
import com.aistudio.familygames.data.GameInfo
import com.aistudio.familygames.data.GameRepository
import com.aistudio.familygames.data.RecordsStore
import com.aistudio.familygames.data.SettingsStore
import com.aistudio.familygames.engine.GameId
import kotlinx.coroutines.launch

/**
 * Home (SPEC §4.1): game picker + records. Top bar: title + mute toggle
 * (one tap, §7.3). Game grid: 8 cards (Canvas-drawn icon, Arabic name,
 * 1-line description, best-record line). Below: tournament, records,
 * settings cards. A «كيف تلعب؟» entry per game (info button — same content
 * as the 3-second overlay).
 */
@Composable
fun HomeScreen(
    settingsStore: SettingsStore,
    recordsStore: RecordsStore,
    sound: SoundEngine,
    onGameSelected: (GameInfo) -> Unit,
    onTournament: () -> Unit,
    onRecords: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val settings by settingsStore.settings.collectAsState(initial = null)
    val records by recordsStore.records.collectAsState(initial = null)
    var howToGame by remember { mutableStateOf<GameInfo?>(null) }

    Column(modifier = modifier.fillMaxSize().padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.app_name),
                fontSize = scaledSp(24f),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false)
            )
            Button(onClick = {
                val mute = settings?.mute ?: false
                scope.launch { settingsStore.setMute(!mute) }
                sound.muted = !mute
            }) {
                Text(text = stringResource(if (settings?.mute == true) R.string.unmute else R.string.mute))
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f, fill = true),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GameRepository.games) { game ->
                Card(
                    onClick = { onGameSelected(game) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        GameIconCanvas(icon = game.icon, modifier = Modifier.fillMaxWidth().height(64.dp))
                        Text(
                            text = stringResource(game.nameRes),
                            fontSize = scaledSp(18f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringResource(game.descriptionRes),
                            fontSize = scaledSp(14f),
                            modifier = Modifier.fillMaxWidth()
                        )
                        val best = records?.bestScore(game.id) ?: 0
                        if (best > 0) {
                            Text(
                                text = stringResource(R.string.best_result, best),
                                fontSize = scaledSp(13f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        TextButton(onClick = { howToGame = game }) {
                            Text(text = stringResource(R.string.how_to_play))
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Button(onClick = onTournament, modifier = Modifier.weight(1f, fill = false)) {
                Text(text = stringResource(R.string.tournament))
            }
            Button(onClick = onRecords, modifier = Modifier.weight(1f, fill = false)) {
                Text(text = stringResource(R.string.records))
            }
            Button(onClick = onSettings, modifier = Modifier.weight(1f, fill = false)) {
                Text(text = stringResource(R.string.settings))
            }
        }
    }

    val howTo = howToGame
    if (howTo != null) {
        AlertDialog(
            onDismissRequest = { howToGame = null },
            title = { Text(text = stringResource(howTo.nameRes)) },
            text = { Text(text = stringResource(howToRes(howTo.id))) },
            confirmButton = {
                TextButton(onClick = { howToGame = null }) {
                    Text(text = stringResource(R.string.start))
                }
            }
        )
    }
}

/** Canvas-drawn game icon (no bitmap assets, SPEC §7.2). */
@Composable
fun GameIconCanvas(icon: GameIcon, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        when (icon) {
            GameIcon.BALL -> drawCircle(Color.White, radius = 24f, center = Offset(cx, cy))
            GameIcon.TANK -> {
                drawCircle(Color(0xFF2E9E5B), radius = 22f, center = Offset(cx, cy))
                drawLine(Color.White, Offset(cx, cy), Offset(cx + 28f, cy), strokeWidth = 6f)
            }
            GameIcon.FLAG -> drawLine(Color(0xFFD64545), Offset(cx, cy - 24f), Offset(cx, cy + 24f), strokeWidth = 6f)
            GameIcon.RING -> drawCircle(Color(0xFFD7CCC8), radius = 26f, center = Offset(cx, cy))
            GameIcon.SNAKE -> {
                drawCircle(Color(0xFF2E9E5B), radius = 10f, center = Offset(cx - 18f, cy))
                drawCircle(Color(0xFF2E9E5B), radius = 10f, center = Offset(cx, cy))
                drawCircle(Color(0xFF2E9E5B), radius = 10f, center = Offset(cx + 18f, cy))
            }
            GameIcon.PUCK -> drawCircle(Color.Black, radius = 18f, center = Offset(cx, cy))
            GameIcon.GRID -> {
                drawLine(Color.White, Offset(cx - 16f, cy - 26f), Offset(cx - 16f, cy + 26f), strokeWidth = 4f)
                drawLine(Color.White, Offset(cx + 16f, cy - 26f), Offset(cx + 16f, cy + 26f), strokeWidth = 4f)
                drawLine(Color.White, Offset(cx - 26f, cy - 16f), Offset(cx + 26f, cy - 16f), strokeWidth = 4f)
                drawLine(Color.White, Offset(cx - 26f, cy + 16f), Offset(cx + 26f, cy + 16f), strokeWidth = 4f)
            }
            GameIcon.GAUGE -> drawArc(Color(0xFFFFD54F), 180f, 180f, false, topLeft = Offset(cx - 26f, cy - 26f), size = androidx.compose.ui.geometry.Size(52f, 52f))
        }
    }
}

private fun howToRes(gameId: GameId): Int = when (gameId) {
    GameId.FOOTBALL -> R.string.how_football
    GameId.TANKS -> R.string.how_tanks
    GameId.RACING -> R.string.how_racing
    GameId.SUMO -> R.string.how_sumo
    GameId.SNAKE -> R.string.how_snake
    GameId.AIR_HOCKEY -> R.string.how_airhockey
    GameId.TIC_TAC_TOE -> R.string.how_tictactoe
    GameId.CATCH_MOMENT -> R.string.how_catchmoment
}
