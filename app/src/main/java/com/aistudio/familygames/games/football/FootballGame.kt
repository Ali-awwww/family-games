package com.aistudio.familygames.games.football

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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * G1 Football renderer + controls (SPEC §3).
 * Drag-to-move + auto-kick on contact. Zones: 2 players = top/bottom
 * halves; 4 players = quadrants. Multi-touch tracked per PointerId
 * (MultiTouchTracker) so 4 simultaneous drags never mix up (F3/F5).
 */
@Composable
fun FootballGameView(
    logic: FootballLogic,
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

    fun zonesFor(w: Float, h: Float): List<ZoneRect> = if (logic.playerCount == 2) {
        listOf(ZoneRect(0f, h / 2f, w, h), ZoneRect(0f, 0f, w, h / 2f))
    } else {
        // Quadrants, diagonal teammates (SPEC §4.3: P1+P3 vs P2+P4, opposite
        // corners team up so teammates are never adjacent):
        // P1 bottom-left, P2 bottom-right, P3 top-right, P4 top-left.
        listOf(
            ZoneRect(0f, h / 2f, w / 2f, h), ZoneRect(w / 2f, h / 2f, w, h),
            ZoneRect(w / 2f, 0f, w, h / 2f), ZoneRect(0f, 0f, w / 2f, h / 2f)
        )
    }
    // Tracker zones follow the measured canvas size (rebuilt on rotation/size change).
    val tracker = remember(size) { MultiTouchTracker(zonesFor(size.width, size.height)) }
    // Zone -> player, 4 players: left-handed mirrors left/right (§4.6) so
    // the bottom-left quadrant belongs to P1 instead of P0; teammates stay
    // diagonal after the mirror. 2 players: halves, mirror is a no-op.
    fun playerForZone(zone: Int): Int = if (logic.playerCount == 2) zone
    else if (leftHanded) listOf(1, 0, 3, 2)[zone] else listOf(0, 1, 2, 3)[zone]

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                if (lastTime == 0L) lastTime = now
                val dt = ((now - lastTime) / 1_000_000).coerceIn(0L, 50L)
                lastTime = now
                clockMs.longValue += dt
                // Bots: chase the ball with a reaction delay + aiming error.
                for (i in 0 until logic.playerCount) {
                    val difficulty = bots.getOrNull(i) ?: continue
                    if (clockMs.longValue < botNextMs[i]) continue
                    botNextMs[i] = clockMs.longValue + difficulty.sampleReactionDelayMs(random).toLong()
                    val (bx, by) = logic.ballPos()
                    val (px, py) = logic.playerPos(i)
                    val error = (random.nextDouble() - 0.5) * 2 * when (difficulty) {
                        BotDifficulty.EASY -> 60.0
                        BotDifficulty.MEDIUM -> 25.0
                        BotDifficulty.HARD -> 8.0
                    } * Math.PI / 180.0
                    val angle = atan2(by - py, bx - px) + error
                    logic.setTarget(i, (px + cos(angle) * 40f).toFloat(), (py + sin(angle) * 40f).toFloat())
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
                        val zones = zonesFor(size.width, size.height)
                        for (change in event.changes) {
                            val id = change.id.value.toInt()
                            when (event.type) {
                                PointerEventType.Press -> {
                                    val zone = zones.indexOfFirst {
                                        it.contains(change.position.x, change.position.y)
                                    }.takeIf { it >= 0 } ?: continue
                                    val player = playerForZone(zone)
                                    if (bots.getOrNull(player) == null) {
                                        tracker.onDown(id, change.position.x, change.position.y)
                                        logic.setTarget(player, change.position.x / size.width * 100f, change.position.y / size.height * 60f)
                                    }
                                }
                                PointerEventType.Move -> {
                                    val zone = tracker.zoneOf(id) ?: continue
                                    val player = playerForZone(zone)
                                    if (bots.getOrNull(player) == null) {
                                        logic.setTarget(player, change.position.x / size.width * 100f, change.position.y / size.height * 60f)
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
            // Pitch.
            drawRect(Color(0xFF2E7D32), topLeft = Offset.Zero, size = this.size)
            drawLine(Color.White, Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = 4f)
            drawCircle(Color.White, radius = 40f, center = Offset(w / 2f, h / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))
            // Goals.
            drawRect(Color.White, topLeft = Offset(0f, h * 0.33f), size = Size(10f, h * 0.34f))
            drawRect(Color.White, topLeft = Offset(w - 10f, h * 0.33f), size = Size(10f, h * 0.34f))
            // Ball.
            val (bx, by) = logic.ballPos()
            drawCircle(Color.White, radius = 12f, center = Offset(bx / 100f * w, by / 60f * h))
            // Players.
            for (i in 0 until logic.playerCount) {
                val (px, py) = logic.playerPos(i)
                drawCircle(playerColor(i), radius = 22f, center = Offset(px / 100f * w, py / 60f * h))
            }
        }
    }
}
