package com.aistudio.familygames.data

import com.aistudio.familygames.R
import com.aistudio.familygames.engine.GameId

/**
 * In-memory registry of the 8 games (SPEC §8.1): id, Arabic name,
 * description, icon kind, and supported player counts. No game logic here.
 * All user-visible strings live in res/values/strings.xml — none hard-coded.
 */
data class GameInfo(
    val id: GameId,
    val nameRes: Int,
    val descriptionRes: Int,
    /** Canvas-drawn icon kind, rendered by HomeScreen (no bitmap assets). */
    val icon: GameIcon,
    /** Minimum and maximum simultaneous human players. */
    val minPlayers: Int,
    val maxPlayers: Int,
    /** Supports the 2v2 team mode (§4.3). */
    val supportsTeams: Boolean,
    /** The team mode is a user CHOICE at 4 players (only tanks: FFA vs
     * 2v2). Football and air hockey are 2v2 by construction at 4 players
     * (§3 G1/G6) — there is no 4-player FFA form, so no switch is shown
     * for them and a dead control is never offered (fix-round F2). */
    val teamModeOptional: Boolean = false
)

enum class GameIcon { BALL, TANK, FLAG, RING, SNAKE, PUCK, GRID, GAUGE }

object GameRepository {
    val games: List<GameInfo> = listOf(
        GameInfo(GameId.FOOTBALL, R.string.game_football, R.string.desc_football, GameIcon.BALL, 1, 4, true),
        GameInfo(GameId.TANKS, R.string.game_tanks, R.string.desc_tanks, GameIcon.TANK, 2, 4, true, teamModeOptional = true),
        GameInfo(GameId.RACING, R.string.game_racing, R.string.desc_racing, GameIcon.FLAG, 2, 4, false),
        GameInfo(GameId.SUMO, R.string.game_sumo, R.string.desc_sumo, GameIcon.RING, 1, 2, false),
        GameInfo(GameId.SNAKE, R.string.game_snake, R.string.desc_snake, GameIcon.SNAKE, 2, 4, false),
        GameInfo(GameId.AIR_HOCKEY, R.string.game_airhockey, R.string.desc_airhockey, GameIcon.PUCK, 1, 4, true),
        GameInfo(GameId.TIC_TAC_TOE, R.string.game_tictactoe, R.string.desc_tictactoe, GameIcon.GRID, 1, 2, false),
        GameInfo(GameId.CATCH_MOMENT, R.string.game_catchmoment, R.string.desc_catchmoment, GameIcon.GAUGE, 2, 4, false)
    )

    fun byId(id: GameId): GameInfo = games.first { it.id == id }
}
