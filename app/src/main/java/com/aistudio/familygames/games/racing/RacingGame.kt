package com.aistudio.familygames.games.racing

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
 * G3 Racing renderer + controls (SPEC §3).
 * One hold button per player (hold = accelerate, release = coast/brake).
 * Lanes are vertical bands; racers climb toward the finish line. Oil
 * slicks are drawn at the same fractions in every lane.
 * Bots lift off before slicks with a probability per level (§5.2 G3).
 */
@Composable
fun RacingGameView(
    logic: RacingLogic,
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
    // Latched lift decisions, one RacingBot for the whole match (F4).
    val racingBot = remember(logic) { RacingBot(logic.playerCount) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                if (lastTime == 0L) lastTime = now
                val dt = ((now - lastTime) / 1_000_000).coerceIn(0L, 50L)
                lastTime = now
                // Bots: hold, but lift off before a slick with level
                // probability. The decision is LATCHED once per slick
                // approach (RacingBot) — re-rolling every frame inverted
                // the spec curve (reviewer: Easy 88% / Medium 3% / Hard 0%
                // spins vs ~60% / ~30% / ~10% specced).
                for (i in 0 until logic.playerCount) {
                    val difficulty = bots.getOrNull(i) ?: continue
                    if (logic.isFinished(i)) continue
                    logic.setHolding(i, racingBot.holding(i, logic.distance(i), logic.speed(i), difficulty, random))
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
            val laneW = w / logic.playerCount
            for (lane in 0 until logic.playerCount) {
                drawRect(
                    if (lane % 2 == 0) Color(0xFF424242) else Color(0xFF4E4E4E),
                    topLeft = Offset(lane * laneW, 0f),
                    size = Size(laneW, h)
                )
                // Slicks (same fractions in every lane).
                for (frac in RacingLogic.SLICK_FRACTIONS) {
                    drawCircle(Color.Black, radius = 14f, center = Offset(lane * laneW + laneW / 2f, frac * h))
                }
            }
            // Finish line at the top.
            drawRect(Color.White, topLeft = Offset(0f, 0f), size = Size(w, 10f))
            // Racers: progress climbs the screen (lap fraction of the current lap).
            for (i in 0 until logic.playerCount) {
                val progress = logic.distance(i) % 1f
                val cx = i * laneW + laneW / 2f
                val cy = h - progress * h
                if (logic.isSpinning(i)) {
                    drawCircle(Color(0xFFFFEB3B), radius = 18f, center = Offset(cx, cy))
                }
                drawCircle(playerColor(i), radius = 20f, center = Offset(cx, cy))
            }
        }
        val alignments = cornerAlignments(leftHanded)
        for (i in 0 until logic.playerCount) {
            if (bots.getOrNull(i) != null) continue
            Box(modifier = Modifier.align(alignments[i]).padding(12.dp)) {
                PlayerButton(
                    label = stringResource(R.string.accelerate),
                    color = playerColor(i),
                    onPress = { logic.setHolding(i, true) },
                    onRelease = { logic.setHolding(i, false) }
                )
            }
        }
    }
}
