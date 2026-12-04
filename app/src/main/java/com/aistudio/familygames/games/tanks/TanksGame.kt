package com.aistudio.familygames.games.tanks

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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * G2 Tanks renderer + controls (SPEC §3).
 * Each player has ROTATE (hold) + FIRE (tap) in their corner. Movement is
 * automatic slow forward drift. Bots rotate toward the nearest tank with
 * an aiming error and fire on the shared 0.8 s cooldown (§5.1).
 */
@Composable
fun TanksGameView(
    logic: TanksLogic,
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
                for (i in 0 until logic.playerCount) {
                    val difficulty = bots.getOrNull(i) ?: continue
                    if (!logic.isAlive(i) || clockMs.longValue < botNextMs[i]) continue
                    botNextMs[i] = clockMs.longValue + difficulty.sampleReactionDelayMs(random).toLong()
                    // Nearest living enemy (teammates are never targets in 2v2).
                    var target = -1
                    var best = Float.MAX_VALUE
                    for (j in 0 until logic.playerCount) {
                        if (j == i || !logic.isAlive(j)) continue
                        if (logic.teamMode && logic.teamOf(j) == logic.teamOf(i)) continue
                        val d = hypot(logic.tankPos(j).first - logic.tankPos(i).first, logic.tankPos(j).second - logic.tankPos(i).second)
                        if (d < best) { best = d; target = j }
                    }
                    if (target < 0) continue
                    val (tx, ty) = logic.tankPos(target)
                    val (mx, my) = logic.tankPos(i)
                    // Hard at 1 life RETREATS (§5.2 G2): rotate to face AWAY
                    // from the enemy so the automatic forward drift carries
                    // the tank away from the fight. The shipped code only
                    // set rotation and spun in place — rotation is not a
                    // retreat, because drift is forward along the facing.
                    if (difficulty == BotDifficulty.HARD && logic.lives(i) == 1) {
                        val away = atan2(my - ty, mx - tx)
                        var diff = away - logic.tankAngle(i)
                        while (diff > Math.PI) diff -= (2 * Math.PI).toFloat()
                        while (diff < -Math.PI) diff += (2 * Math.PI).toFloat()
                        logic.setRotating(i, if (diff > 0.1f) 1 else if (diff < -0.1f) -1 else 0)
                        continue
                    }
                    // Aim (§5.2 G2 — the shipped 20°/10°/3° aimed at every
                    // level): Easy fires in a RANDOM direction, never aims;
                    // Medium ±20°, Hard ±6°.
                    val want = when (difficulty) {
                        BotDifficulty.EASY -> random.nextDouble() * 2 * Math.PI
                        else -> {
                            val error = (random.nextDouble() - 0.5) * 2 *
                                (difficulty.tankAimErrorDegrees ?: 0.0) * Math.PI / 180.0
                            atan2(ty - my, tx - mx) + error
                        }
                    }
                    var diff = want - logic.tankAngle(i)
                    while (diff > Math.PI) diff -= (2 * Math.PI).toFloat()
                    while (diff < -Math.PI) diff += (2 * Math.PI).toFloat()
                    logic.setRotating(i, if (diff > 0.1f) 1 else if (diff < -0.1f) -1 else 0)
                    if (abs(diff) < 0.3f && random.nextDouble() > difficulty.errorRate) {
                        if (logic.fire(i)) sound.tap()
                    }
                }
                logic.tick(dt)
                frame++
                if (logic.isFinished && !finished) {
                    finished = true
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
            drawRect(Color(0xFF3E2723), topLeft = Offset.Zero, size = this.size)
            for ((ox, oy) in logic.obstacles) {
                drawRect(Color(0xFF8D6E63), topLeft = Offset(ox / 100f * w - 18f, oy / 100f * h - 18f), size = androidx.compose.ui.geometry.Size(36f, 36f))
            }
            for (i in 0 until logic.playerCount) {
                if (!logic.isAlive(i)) continue
                val (tx, ty) = logic.tankPos(i)
                val cx = tx / 100f * w
                val cy = ty / 100f * h
                drawCircle(playerColor(i), radius = 20f, center = Offset(cx, cy))
                val a = logic.tankAngle(i)
                drawLine(Color.White, Offset(cx, cy), Offset(cx + cos(a) * 30f, cy + sin(a) * 30f), strokeWidth = 6f)
            }
        }
        // Corner control clusters (one per player; diagonal teammates per §4.3).
        // Left-handed mirrors the clusters (§4.6) — see cornerAlignments.
        val alignments = cornerAlignments(leftHanded)
        for (i in 0 until logic.playerCount) {
            if (bots.getOrNull(i) != null) continue
            Column(
                modifier = Modifier
                    .align(alignments[i])
                    .padding(12.dp)
            ) {
                PlayerButton(
                    label = stringResource(R.string.rotate),
                    color = playerColor(i),
                    onPress = { logic.setRotating(i, 1) },
                    onRelease = { logic.setRotating(i, 0) }
                )
                PlayerButton(
                    label = stringResource(R.string.fire),
                    color = playerColor(i),
                    onClick = { if (logic.fire(i)) sound.tap() }
                )
            }
        }
    }
}
