package com.aistudio.familygames.games.snake

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aistudio.familygames.R
import com.aistudio.familygames.audio.SoundEngine
import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.MatchResult
import com.aistudio.familygames.ui.components.PlayerButton
import com.aistudio.familygames.ui.cornerAlignments
import com.aistudio.familygames.ui.theme.playerColor

/**
 * G5 Snake renderer + controls (SPEC §3).
 * TURN LEFT / TURN RIGHT buttons per player corner. The snake moves
 * forward automatically at a fixed speed (same for all).
 * Bots steer toward the nearest food with a wrong-turn probability (§5.2 G5),
 * using only visible positions (no hidden data).
 */
@Composable
fun SnakeGameView(
    logic: SnakeLogic,
    bots: List<BotDifficulty?>,
    sound: SoundEngine,
    onFinished: (MatchResult) -> Unit,
    modifier: Modifier = Modifier,
    leftHanded: Boolean = false
) {
    var frame by remember { mutableIntStateOf(0) }
    var lastTime by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }
    val random = remember { java.util.Random() }
    val botNextMs = remember { LongArray(logic.playerCount) { 0L } }
    val clockMs = remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                if (lastTime == 0L) lastTime = now
                val dt = ((now - lastTime) / 1_000_000).coerceIn(0L, 50L)
                lastTime = now
                clockMs.longValue += dt
                // Bots: steer toward the food (pure helper in SnakeLogic).
                // The shipped bot turned left or right on EVERY decision
                // tick — no go-straight branch, no wall/body avoidance
                // (F4). Now: chase food, go straight when it is straight
                // ahead, avoid walls (Medium+) and bodies (Hard), with the
                // level's error roll on top.
                for (i in 0 until logic.playerCount) {
                    val difficulty = bots.getOrNull(i) ?: continue
                    if (!logic.isAlive(i) || clockMs.longValue < botNextMs[i]) continue
                    botNextMs[i] = clockMs.longValue + difficulty.sampleReactionDelayMs(random).toLong()
                    val bodies = (0 until logic.playerCount).flatMap { logic.cells(it) }
                    when (
                        snakeBotAction(
                            logic.head(i), logic.direction(i), logic.food,
                            bodies, difficulty, random
                        )
                    ) {
                        SnakeBotAction.LEFT -> logic.turnLeft(i)
                        SnakeBotAction.RIGHT -> logic.turnRight(i)
                        SnakeBotAction.STRAIGHT -> Unit // keep heading
                    }
                }
                logic.tick(dt)
                frame++
                if (logic.isFinished && !finished) {
                    finished = true
                    sound.win()
                    logic.result?.let { onFinished(it) }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frame
            val w = this.size.width
            val h = this.size.height
            val cellW = w / SnakeLogic.COLS
            val cellH = h / SnakeLogic.ROWS
            drawRect(Color(0xFF1B5E20), topLeft = Offset.Zero, size = this.size)
            val (fx, fy) = logic.food
            drawCircle(
                Color(0xFFFFEB3B), radius = minOf(cellW, cellH) * 0.4f,
                center = Offset((fx + 0.5f) * cellW, (fy + 0.5f) * cellH)
            )
            for (i in 0 until logic.playerCount) {
                if (!logic.isAlive(i)) continue
                for ((cx, cy) in logic.cells(i)) {
                    drawRect(
                        playerColor(i),
                        topLeft = Offset(cx * cellW + 1f, cy * cellH + 1f),
                        size = Size(cellW - 2f, cellH - 2f)
                    )
                }
            }
        }
        val alignments = cornerAlignments(leftHanded)
        for (i in 0 until logic.playerCount) {
            if (bots.getOrNull(i) != null) continue
            Column(
                modifier = Modifier.align(alignments[i]).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlayerButton(
                    label = stringResource(R.string.turn_left),
                    color = playerColor(i),
                    onClick = { logic.turnLeft(i); sound.tap() }
                )
                PlayerButton(
                    label = stringResource(R.string.turn_right),
                    color = playerColor(i),
                    onClick = { logic.turnRight(i); sound.tap() }
                )
            }
        }
    }
}
