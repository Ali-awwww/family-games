package com.aistudio.familygames.games.catchmoment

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
 * G8 Catch the Moment renderer + controls (SPEC §3).
 * Each player has their own vertical gauge (different zone position per
 * player, same size) + ONE big STOP button. Precision timing, not speed.
 * Bots are driven inside the logic (setBot) with a timing error per level.
 */
@Composable
fun CatchMomentGameView(
    logic: CatchMomentLogic,
    bots: List<BotDifficulty?>,
    sound: SoundEngine,
    onFinished: (MatchResult) -> Unit,
    modifier: Modifier = Modifier,
    leftHanded: Boolean = false
) {
    var frame by remember { mutableIntStateOf(0) }
    var lastTime by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }

    // Register bots once: the logic stops them with a timing error (§5.2 G8).
    LaunchedEffect(Unit) {
        for (i in 0 until logic.playerCount) {
            bots.getOrNull(i)?.let { logic.setBot(i, it) }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                if (lastTime == 0L) lastTime = now
                val dt = ((now - lastTime) / 1_000_000).coerceIn(0L, 50L)
                lastTime = now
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
            val gaugeW = 48f
            val gaugeH = h * 0.55f
            val gaugeTop = h * 0.12f
            for (i in 0 until logic.playerCount) {
                val gx = when (i) {
                    0 -> w * 0.12f
                    1 -> w * 0.88f - gaugeW
                    2 -> w * 0.32f
                    else -> w * 0.68f - gaugeW
                }
                // Left-handed mirrors the gauges too (§4.6), so each
                // player's STOP button stays under their own gauge.
                val drawX = if (leftHanded) w - gx - gaugeW else gx
                // Gauge background.
                drawRect(Color(0xFF37474F), topLeft = Offset(drawX, gaugeTop), size = Size(gaugeW, gaugeH))
                // Golden zone.
                val size = logic.zoneSize(i)
                val center = logic.zoneCenter(i)
                val zoneH = size * gaugeH
                val zoneTop = gaugeTop + (1f - center) * gaugeH - zoneH / 2f
                drawRect(Color(0xFFFFD54F), topLeft = Offset(drawX, zoneTop), size = Size(gaugeW, zoneH))
                // Marker (sweeps up and down).
                val markerY = gaugeTop + (1f - logic.marker(i)) * gaugeH
                drawLine(Color.White, Offset(drawX - 8f, markerY), Offset(drawX + gaugeW + 8f, markerY), strokeWidth = 8f)
                // Player colour dot + total points.
                drawCircle(playerColor(i), radius = 16f, center = Offset(drawX + gaugeW / 2f, gaugeTop + gaugeH + 30f))
            }
        }
        val alignments = cornerAlignments(leftHanded)
        for (i in 0 until logic.playerCount) {
            if (bots.getOrNull(i) != null) continue
            Box(modifier = Modifier.align(alignments[i]).padding(12.dp)) {
                PlayerButton(
                    label = stringResource(R.string.stop_marker),
                    color = playerColor(i),
                    onClick = {
                        val points = logic.stop(i)
                        if (points >= 0) sound.tap()
                    }
                )
            }
        }
    }
    @Suppress("UNUSED_VARIABLE")
    val unused = frame
}
