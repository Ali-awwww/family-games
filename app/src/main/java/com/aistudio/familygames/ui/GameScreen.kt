package com.aistudio.familygames.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.aistudio.familygames.data.GameInfo
import com.aistudio.familygames.data.RecordsStore
import com.aistudio.familygames.data.SettingsStore
import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult
import com.aistudio.familygames.games.airhockey.AirHockeyGameView
import com.aistudio.familygames.games.airhockey.AirHockeyLogic
import com.aistudio.familygames.games.catchmoment.CatchMomentGameView
import com.aistudio.familygames.games.catchmoment.CatchMomentLogic
import com.aistudio.familygames.games.football.FootballGameView
import com.aistudio.familygames.games.football.FootballLogic
import com.aistudio.familygames.games.racing.RacingGameView
import com.aistudio.familygames.games.racing.RacingLogic
import com.aistudio.familygames.games.snake.SnakeGameView
import com.aistudio.familygames.games.snake.SnakeLogic
import com.aistudio.familygames.games.sumo.SumoGameView
import com.aistudio.familygames.games.sumo.SumoLogic
import com.aistudio.familygames.games.tanks.TanksGameView
import com.aistudio.familygames.games.tanks.TanksLogic
import com.aistudio.familygames.games.tictactoe.TicTacToeGameView
import com.aistudio.familygames.games.tictactoe.TicTacToeLogic
import com.aistudio.familygames.ui.components.ResultRow
import com.aistudio.familygames.ui.components.ResultsCard
import com.aistudio.familygames.ui.components.Scoreboard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Generic game host (SPEC §4.4/§4.7, §8.1): arena + player controls +
 * pause + how-to overlay + results. One pause button pauses ALL players
 * at once; resume needs a 3-2-1 countdown so nobody gains an advantage.
 *
 * Pause works by removing the game view from composition (its frame loop
 * cancels) and re-adding it after the countdown.
 */
enum class GamePhase { HOW_TO, PLAYING, PAUSED, COUNTDOWN, RESULTS }

@Composable
fun GameScreen(
    game: GameInfo,
    playerCount: Int,
    bots: List<BotDifficulty?>,
    sound: SoundEngine,
    settingsStore: SettingsStore,
    recordsStore: RecordsStore,
    onExit: () -> Unit,
    onMatchFinished: ((MatchResult) -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** 2v2 team mode (§4.3): picked in PlayerCountScreen, carried through
     * MainActivity. Only tanks reads it (FFA vs teams); football and air
     * hockey are 2v2 by construction at 4 players. */
    teamMode: Boolean = false
) {
    val scope = rememberCoroutineScope()
    val howToShown by settingsStore.howToShown(game.id.name).collectAsState(initial = false)
    // Handedness (§4.6) is read live so the control zones mirror.
    val settings by settingsStore.settings.collectAsState(initial = null)
    val leftHanded = settings?.leftHanded == true
    var phase by remember { mutableStateOf(if (howToShown) GamePhase.PLAYING else GamePhase.HOW_TO) }
    var countdown by remember { mutableIntStateOf(3) }
    var result by remember { mutableStateOf<MatchResult?>(null) }
    // Scoreboard refresh ticker: game-logic fields are plain vars, so the
    // host recomposes the scoreboard 4x/second while playing.
    var scoreTick by remember { mutableIntStateOf(0) }

    // Returning players never see the overlay again (§4.7): skip it as soon
    // as the persisted flag loads as shown.
    LaunchedEffect(howToShown) {
        if (howToShown && phase == GamePhase.HOW_TO) phase = GamePhase.PLAYING
    }

    LaunchedEffect(phase) {
        while (phase == GamePhase.PLAYING) {
            delay(250)
            scoreTick++
        }
    }

    // The logic instance lives here so pause/resume keeps the match state.
    val football = remember(game.id) { if (game.id == GameId.FOOTBALL) FootballLogic(playerCount) else null }
    val tanks = remember(game.id) { if (game.id == GameId.TANKS) TanksLogic(playerCount, teamMode) else null }
    val racing = remember(game.id) { if (game.id == GameId.RACING) RacingLogic(playerCount) else null }
    val sumo = remember(game.id) { if (game.id == GameId.SUMO) SumoLogic() else null }
    val snake = remember(game.id) { if (game.id == GameId.SNAKE) SnakeLogic(playerCount) else null }
    val hockey = remember(game.id) { if (game.id == GameId.AIR_HOCKEY) AirHockeyLogic(playerCount) else null }
    val tictactoe = remember(game.id) { if (game.id == GameId.TIC_TAC_TOE) TicTacToeLogic() else null }
    val catchMoment = remember(game.id) { if (game.id == GameId.CATCH_MOMENT) CatchMomentLogic(playerCount) else null }

    fun finishMatch(matchResult: MatchResult) {
        result = matchResult
        phase = GamePhase.RESULTS
        sound.win()
        // Records: per-game best raw score + wins (SPEC §6.3).
        scope.launch {
            matchResult.rawScores.forEachIndexed { index, raw ->
                recordsStore.recordMatch(game.id, raw, matchResult.ranks[index] == 1)
            }
        }
        onMatchFinished?.invoke(matchResult)
    }

    // 3-2-1 countdown on resume.
    LaunchedEffect(phase) {
        if (phase == GamePhase.COUNTDOWN) {
            countdown = 3
            while (countdown > 0) {
                delay(1000)
                countdown--
            }
            phase = GamePhase.PLAYING
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (phase) {
            GamePhase.HOW_TO -> {
                HowToPlayOverlay(
                    gameName = stringResource(game.nameRes),
                    howToText = stringResource(howToRes(game.id)),
                    onDismiss = {
                        scope.launch { settingsStore.setHowToShown(game.id.name) }
                        phase = GamePhase.PLAYING
                    }
                )
            }
            GamePhase.PAUSED -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = stringResource(R.string.pause), fontSize = scaledSp(24f), fontWeight = FontWeight.Bold)
                    Button(
                        onClick = { phase = GamePhase.COUNTDOWN },
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
                    ) { Text(text = stringResource(R.string.resume)) }
                    Button(
                        onClick = onExit,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) { Text(text = stringResource(R.string.quit)) }
                }
            }
            GamePhase.COUNTDOWN -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = "$countdown", fontSize = scaledSp(72f), fontWeight = FontWeight.Bold)
                }
            }
            GamePhase.RESULTS -> {
                val r = result
                if (r != null) {
                    ResultsCard(
                        title = stringResource(R.string.results),
                        rows = r.rawScores.indices.map { i ->
                            ResultRow(
                                rank = r.ranks[i],
                                playerName = "P${i + 1}",
                                detail = "${r.rawScores[i]}",
                                points = r.tournamentPoints[i]
                            )
                        },
                        onNext = onExit,
                        nextLabel = stringResource(R.string.back_home)
                    )
                }
            }
            GamePhase.PLAYING -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                        Text(
                            text = stringResource(game.nameRes),
                            fontSize = scaledSp(18f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Button(onClick = { phase = GamePhase.PAUSED }) {
                            Text(text = stringResource(R.string.pause))
                        }
                    }
                    androidx.compose.runtime.key(scoreTick) {
                        Scoreboard(
                            scores = when (game.id) {
                            GameId.FOOTBALL -> listOf(football!!.score(0), football.score(1))
                            GameId.TANKS -> (0 until playerCount).map { tanks!!.lives(it) }
                            GameId.RACING -> (0 until playerCount).map { racing!!.distance(it).toInt() }
                            GameId.SUMO -> listOf(sumo!!.roundWins(0), sumo.roundWins(1))
                            GameId.SNAKE -> (0 until playerCount).map { snake!!.points(it) }
                            GameId.AIR_HOCKEY -> listOf(hockey!!.score(0), hockey.score(1))
                            GameId.TIC_TAC_TOE -> listOf(tictactoe!!.matchWins(0), tictactoe.matchWins(1))
                            GameId.CATCH_MOMENT -> (0 until playerCount).map { catchMoment!!.totalPoints(it) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Box(modifier = Modifier.weight(1f, fill = true)) {
                        when (game.id) {
                            GameId.FOOTBALL -> FootballGameView(football!!, bots, sound, ::finishMatch, leftHanded = leftHanded)
                            GameId.TANKS -> TanksGameView(tanks!!, bots, sound, ::finishMatch, leftHanded = leftHanded)
                            GameId.RACING -> RacingGameView(racing!!, bots, sound, ::finishMatch, leftHanded = leftHanded)
                            GameId.SUMO -> SumoGameView(sumo!!, bots, sound, ::finishMatch)
                            GameId.SNAKE -> SnakeGameView(snake!!, bots, sound, ::finishMatch, leftHanded = leftHanded)
                            GameId.AIR_HOCKEY -> AirHockeyGameView(hockey!!, bots, sound, ::finishMatch, leftHanded = leftHanded)
                            GameId.TIC_TAC_TOE -> TicTacToeGameView(tictactoe!!, bots, sound, ::finishMatch)
                            GameId.CATCH_MOMENT -> CatchMomentGameView(catchMoment!!, bots, sound, ::finishMatch, leftHanded = leftHanded)
                        }
                    }
                }
            }
        }
    }
}

/** Total slots for a game (fix-round F2).
 * Football and air hockey are 1v1 / 2v2 by construction (§3 G1/G6, §4.3):
 * 4 humans means 4 slots — the team game — never 2. (The shipped code
 * hardcoded them to 2, so FootballLogic(4) was unreachable dead code and
 * P3/P4 scored 0 in 4-player tournaments.) Tanks takes 4 slots at 4
 * humans too (FFA unless teamMode is on — teamMode changes the rules,
 * not the slot count). Sumo / tic-tac-toe stay 2. */
fun totalSlots(gameId: GameId, humans: Int, addBots: Boolean): Int = when (gameId) {
    GameId.FOOTBALL, GameId.AIR_HOCKEY -> if (humans == 4) 4 else 2
    GameId.SUMO, GameId.TIC_TAC_TOE -> 2
    else -> if (addBots) 4 else humans.coerceAtLeast(2)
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
