package com.aistudio.familygames.games.sumo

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aistudio.familygames.R
import com.aistudio.familygames.audio.SoundEngine
import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.MatchResult
import com.aistudio.familygames.ui.components.PlayerButton
import com.aistudio.familygames.ui.theme.playerColor
import kotlin.math.hypot

/**
 * G4 Sumo renderer + controls (SPEC §3).
 * PUSH (tap = shove, 0.35 s cooldown) + DODGE (tap = sidestep, 1.2 s).
 * Bots shove with rhythm and dodge with a probability per level (§5.2 G4).
 */
@Composable
fun SumoGameView(
    logic: SumoLogic,
    bots: List<BotDifficulty?>,
    sound: SoundEngine,
    onFinished: (MatchResult) -> Unit,
    modifier: Modifier = Modifier
) {
    var frame by remember { mutableIntStateOf(0) }
    var lastTime by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }
    val random = remember { java.util.Random() }
    val botNextMs = remember { LongArray(2) { 0L } }
    val clockMs = remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                if (lastTime == 0L) lastTime = now
                val dt = ((now - lastTime) / 1_000_000).coerceIn(0L, 50L)
                lastTime = now
                clockMs.longValue += dt
                for (i in 0..1) {
                    val difficulty = bots.getOrNull(i) ?: continue
                    if (clockMs.longValue < botNextMs[i]) continue
                    botNextMs[i] = clockMs.longValue + difficulty.sampleReactionDelayMs(random).toLong()
                    val (mx, my) = logic.playerPos(i)
                    val (ox, oy) = logic.playerPos(1 - i)
                    val dist = hypot(ox - mx, oy - my)
                    // Dodge incoming shoves with a probability per level.
                    if (difficulty == BotDifficulty.HARD && random.nextDouble() < 0.7 ||
                        difficulty == BotDifficulty.MEDIUM && random.nextDouble() < 0.4
                    ) {
                        logic.dodge(i)
                    }
                    if (dist < SumoLogic.PUSH_RANGE && random.nextDouble() > difficulty.errorRate) {
                        if (logic.push(i)) sound.tap()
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
            val cx = w / 2f
            val cy = h / 2f
            val radius = minOf(w, h) * 0.42f
            drawCircle(Color(0xFFD7CCC8), radius = radius, center = Offset(cx, cy))
            drawCircle(Color(0xFF8D6E63), radius = radius, center = Offset(cx, cy), style = Stroke(width = 6f))
            for (i in 0..1) {
                val (px, py) = logic.playerPos(i)
                drawCircle(
                    playerColor(i), radius = 26f,
                    center = Offset(px / 100f * w, py / 100f * h)
                )
            }
        }
        val alignments = listOf(Alignment.BottomCenter, Alignment.TopCenter)
        for (i in 0..1) {
            if (bots.getOrNull(i) != null) continue
            Column(
                modifier = Modifier.align(alignments[i]).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlayerButton(
                    label = stringResource(R.string.push),
                    color = playerColor(i),
                    onClick = { if (logic.push(i)) sound.tap() }
                )
                PlayerButton(
                    label = stringResource(R.string.dodge),
                    color = playerColor(i),
                    onClick = { logic.dodge(i) }
                )
            }
        }
    }
}
