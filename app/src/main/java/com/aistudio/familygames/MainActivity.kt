package com.aistudio.familygames

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.aistudio.familygames.data.GameInfo
import com.aistudio.familygames.data.SettingsDefaults
import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.ui.GameScreen
import com.aistudio.familygames.ui.HomeScreen
import com.aistudio.familygames.ui.PlayerCountScreen
import com.aistudio.familygames.ui.RecordsScreen
import com.aistudio.familygames.ui.SettingsScreen
import com.aistudio.familygames.ui.TournamentScreen
import com.aistudio.familygames.ui.theme.FamilyGamesTheme
import com.aistudio.familygames.ui.theme.LocalFontScale

/**
 * Single activity, Compose NavHost (SPEC §8.1).
 * Portrait, locked (manifest). The mute state is read before any sound is
 * first played: the sound engine is synced from DataStore on launch.
 */
data class MatchConfig(
    val game: GameInfo,
    val playerCount: Int,
    val bots: List<BotDifficulty?>,
    /** 2v2 team mode (§4.3) — picked in PlayerCountScreen, no longer
     * discarded here (fix-round F2: the shipped code dropped it). */
    val teamMode: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as FamilyGamesApp
        setContent {
            // Declared FIRST (fix round 2, R1): `fontScale` below reads
            // `settings`, and `collectAsState` must stay inside the
            // setContent lambda (it is @Composable). It was previously
            // declared inside the nested CompositionLocalProvider block
            // (old L57), out of scope at the fontScale computation —
            // `unresolved reference 'settings'`, no APK could build.
            val settings by app.settingsStore.settings.collectAsState(initial = null)
            // Font scale (§4.6): the persisted size multiplies every UI
            // text size — theme typography (FamilyGamesTheme) and every
            // explicit fontSize via scaledSp (fix-round F3).
            val fontScale = settings?.let {
                SettingsDefaults.fontScale(it.fontSize)
            } ?: 1.0f
            FamilyGamesTheme(fontScale = fontScale) {
                CompositionLocalProvider(LocalFontScale provides fontScale) {
                val navController = rememberNavController()
                var matchConfig by remember { mutableStateOf<MatchConfig?>(null) }
                var pickerGame by remember { mutableStateOf<GameInfo?>(null) }
                // Sync the sound engine from persisted settings BEFORE any
                // sound plays (mute persists, never auto-unmutes — §7.3).
                settings?.let {
                    app.soundEngine.muted = it.mute
                    app.soundEngine.volume = it.effectsVolume
                }
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            settingsStore = app.settingsStore,
                            recordsStore = app.recordsStore,
                            sound = app.soundEngine,
                            onGameSelected = { game ->
                                pickerGame = game
                                navController.navigate("picker")
                            },
                            onTournament = { navController.navigate("tournament") },
                            onRecords = { navController.navigate("records") },
                            onSettings = { navController.navigate("settings") }
                        )
                    }
                    composable("picker") {
                        val game = pickerGame
                        if (game != null) {
                            PlayerCountScreen(
                                game = game,
                                onStart = { playerCount, bots, teamMode ->
                                    matchConfig = MatchConfig(game, playerCount, bots, teamMode)
                                    navController.navigate("game")
                                }
                            )
                        }
                    }
                    composable("game") {
                        val config = matchConfig
                        if (config != null) {
                            GameScreen(
                                game = config.game,
                                playerCount = config.playerCount,
                                bots = config.bots,
                                sound = app.soundEngine,
                                settingsStore = app.settingsStore,
                                recordsStore = app.recordsStore,
                                onExit = { navController.popBackStack("home", false) },
                                teamMode = config.teamMode
                            )
                        }
                    }
                    composable("tournament") {
                        TournamentScreen(
                            sound = app.soundEngine,
                            settingsStore = app.settingsStore,
                            recordsStore = app.recordsStore,
                            onExit = { navController.popBackStack("home", false) }
                        )
                    }
                    composable("records") {
                        RecordsScreen(recordsStore = app.recordsStore)
                    }
                    composable("settings") {
                        SettingsScreen(
                            settingsStore = app.settingsStore,
                            recordsStore = app.recordsStore,
                            sound = app.soundEngine
                        )
                    }
                }
                }
            }
        }
    }
}
