package com.aistudio.familygames.games.airhockey

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import com.aistudio.familygames.audio.SoundEngine
import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.MatchResult
import com.aistudio.familygames.engine.MultiTouchTracker
import com.aistudio.familygames.engine.ZoneRect
import com.aistudio.familygames.ui.theme.playerColor

/**
 * G6 Air hockey renderer + controls (SPEC §3).
 * Drag your mallet with a finger anywhere in your half (genre-standard).
 * Mallet speed capped identically for human and bot; mallets cannot cross
 * the centre line. Bots track the puck with a reaction delay and a
 * positioning error, using CURRENT puck velocity only (§5.2 G6).
 */
@Composable
fun AirHockeyGameView(
    logic: AirHockeyLogic,
    bots: List<BotDifficulty?>,
    sound: SoundEngine,
    onFinished: (MatchResult) -> Unit,
    modifier: Modifier = Modifier,
    leftHanded: Boolean = false
) {
    var frame by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(Size.Zero) }
    var lastTime by remember { mutableLongStateOf(0L) }
    var lastGoals by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    val random = remember { java.util.Random() }
    val botNextMs = remember { LongArray(logic.playerCount) { 0L } }
    val clockMs = remember { mutableLongStateOf(0L) }

    // Drag zones, one per player (zone index = player index).
    // 2 players = top/bottom halves; 4 players = quadrants, diagonal
    // teammates (§4.3: P0 bottom-left, P1 top-left, P2 bottom-right,
    // P3 top-right). Left-handed mirrors left/right (§4.6) — teammates
    // stay diagonal after the mirror.
    fun zonesFor(w: Float, h: Float): List<ZoneRect> = if (logic.playerCount == 2) {
        listOf(
            ZoneRect(0f, h / 2f, w, h), // P0 bottom
            ZoneRect(0f, 0f, w, h / 2f) // P1 top
        )
    } else {
        val bl = ZoneRect(0f, h / 2f, w / 2f, h)
        val tl = ZoneRect(0f, 0f, w / 2f, h / 2f)
        val br = ZoneRect(w / 2f, h / 2f, w, h)
        val tr = ZoneRect(w / 2f, 0f, w, h / 2f)
        if (leftHanded) listOf(br, tr, bl, tl) else listOf(bl, tl, br, tr)
    }
    val tracker = remember(size, leftHanded) {
        MultiTouchTracker(zonesFor(size.width, size.height))
    }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                if (lastTime == 0L) lastTime = now
                val dt = ((now - lastTime) / 1_000_000).coerceIn(0L, 50L)
                lastTime = now
                clockMs.longValue += dt
                for (i in 0 until logic.playerCount) {
                    val difficulty = bots.getOrNull(i) ?: continue
                    if (clockMs.longValue < botNextMs[i]) continue
                    botNextMs[i] = clockMs.longValue + difficulty.sampleReactionDelayMs(random).toLong()
                    val (px, py) = logic.puckPos()
                    // Positioning error per level from its OWN field
                    // (§5.2 G6) — the shipped code reused the G8 timing
                    // error, which is the wrong field for this game.
                    val err = (random.nextDouble() - 0.5) * 2 * difficulty.airHockeyPositionError
                    val targetY = if (logic.teamOf(i) == 0) {
                        // Bottom team: stay between the puck and its goal.
                        (py + 12f).coerceIn(55f, 98f)
                    } else {
                        (py - 12f).coerceIn(2f, 45f)
                    }
                    // 2v2: each mallet guards its own side of the table,
                    // so the two teammates cover the full width together.
                    val targetX = if (logic.playerCount == 4) {
                        (px + err).toFloat().coerceIn(if (i < 2) 2f else 30f, if (i < 2) 30f else 58f)
                    } else {
                        (px + err).toFloat()
                    }
                    logic.setMalletTarget(i, targetX, targetY)
                }
                logic.tick(dt)
                val goals = logic.score(0) + logic.score(1)
                if (goals > lastGoals) {
                    sound.goal()
                    lastGoals = goals
                }
                frame++
                if (logic.isFinished && !finished) {
                    finished = true
                    logic.result?.let { onFinished(it) }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(size) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        for (change in event.changes) {
                            val id = change.id.value.toInt()
                            when (event.type) {
                                PointerEventType.Press -> {
                                    // Zone index = player index (halves for
                                    // 2 players, quadrants for 4).
                                    val player = tracker.onDown(id, change.position.x, change.position.y) ?: continue
                                    if (bots.getOrNull(player) == null) {
                                        logic.setMalletTarget(player, change.position.x / size.width * 60f, change.position.y / size.height * 100f)
                                    }
                                }
                                PointerEventType.Move -> {
                                    val zone = tracker.zoneOf(id) ?: continue
                                    if (bots.getOrNull(zone) == null) {
                                        logic.setMalletTarget(zone, change.position.x / size.width * 60f, change.position.y / size.height * 100f)
                                    }
                                }
                                PointerEventType.Release -> tracker.onUp(id)
                                else -> Unit
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frame
            val w = this.size.width
            val h = this.size.height
            drawRect(Color(0xFF1565C0), topLeft = Offset.Zero, size = this.size)
            drawLine(Color.White, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 4f)
            drawCircle(Color.White, radius = 50f, center = Offset(w / 2f, h / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))
            // Goals.
            drawRect(Color.White, topLeft = Offset(w * 0.33f, 0f), size = Size(w * 0.34f, 8f))
            drawRect(Color.White, topLeft = Offset(w * 0.33f, h - 8f), size = Size(w * 0.34f, 8f))
            // Puck.
            val (px, py) = logic.puckPos()
            drawCircle(Color.Black, radius = 12f, center = Offset(px / 60f * w, py / 100f * h))
            // Mallets.
            for (i in 0 until logic.playerCount) {
                val (mx, my) = logic.malletPos(i)
                drawCircle(playerColor(i), radius = 24f, center = Offset(mx / 60f * w, my / 100f * h))
            }
        }
    }
}
