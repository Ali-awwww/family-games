package com.aistudio.familygames.games.snake

import com.aistudio.familygames.engine.BotDifficulty
import com.aistudio.familygames.engine.GameEngine
import com.aistudio.familygames.engine.GameId
import com.aistudio.familygames.engine.MatchResult

/** One snake-bot steering decision (fix-round F4). */
enum class SnakeBotAction { STRAIGHT, LEFT, RIGHT }

/**
 * Deterministic steering choice for a snake bot — PURE, no randomness
 * (fix-round F4). The shipped bot turned left or right on EVERY decision
 * tick: there was no "continue straight" branch, so a bot heading straight
 * at the food still turned away, and no level avoided walls or bodies.
 *
 * Preference order: (1) the move that heads toward the food — STRAIGHT
 * when the food is already straight ahead, which is the go-straight branch
 * the shipped bot lacked; (2) straight; (3) the other turn. Each candidate
 * is checked against the hazards the level avoids (Medium: walls; Hard:
 * walls + bodies, using only visible body positions); the first safe
 * candidate wins. If every candidate is lethal, the food direction is kept
 * (the snake is doomed anyway — chasing food is the best bad move).
 */
fun snakeBotPreferredAction(
    head: Pair<Int, Int>,
    dir: Int, // 0 = up, 1 = right, 2 = down, 3 = left
    food: Pair<Int, Int>,
    bodies: List<Pair<Int, Int>>, // every snake's cells (own body included)
    avoidWalls: Boolean,
    avoidBodies: Boolean
): SnakeBotAction {
    val (hx, hy) = head
    val dx = food.first - hx
    val dy = food.second - hy
    // Direction that heads most directly at the food.
    val preferredDir = when {
        dx == 0 && dy == 0 -> dir
        kotlin.math.abs(dx) >= kotlin.math.abs(dy) -> if (dx > 0) 1 else 3
        else -> if (dy > 0) 2 else 0
    }
    val leftDir = (dir + 3) % 4
    val rightDir = (dir + 1) % 4
    val towardFood: SnakeBotAction? = when (preferredDir) {
        dir -> SnakeBotAction.STRAIGHT
        leftDir -> SnakeBotAction.LEFT
        rightDir -> SnakeBotAction.RIGHT
        else -> null // food is directly behind: no turn heads at it
    }
    // Candidates in preference order, deduplicated.
    val candidates = listOfNotNull(
        towardFood, SnakeBotAction.STRAIGHT,
        SnakeBotAction.LEFT, SnakeBotAction.RIGHT
    ).distinct()
    fun nextCell(action: SnakeBotAction): Pair<Int, Int> {
        val d = when (action) {
            SnakeBotAction.STRAIGHT -> dir
            SnakeBotAction.LEFT -> leftDir
            SnakeBotAction.RIGHT -> rightDir
        }
        return when (d) {
            0 -> hx to hy - 1
            1 -> hx + 1 to hy
            2 -> hx to hy + 1
            else -> hx - 1 to hy
        }
    }
    fun lethal(cell: Pair<Int, Int>): Boolean {
        val (x, y) = cell
        if (avoidWalls && (x !in 0 until SnakeLogic.COLS || y !in 0 until SnakeLogic.ROWS)) return true
        if (avoidBodies && cell in bodies) return true
        return false
    }
    return candidates.firstOrNull { !lethal(nextCell(it)) } ?: candidates.first()
}

/**
 * Full bot decision for one tick: the level's error roll first (a wrong
 * turn with probability [BotDifficulty.errorRate] — Easy genuinely makes
 * mistakes), otherwise the deterministic preferred action above. The
 * error roll can still turn into a wall/body: that IS the level's mistake.
 */
fun snakeBotAction(
    head: Pair<Int, Int>,
    dir: Int,
    food: Pair<Int, Int>,
    bodies: List<Pair<Int, Int>>,
    difficulty: BotDifficulty,
    random: java.util.Random
): SnakeBotAction {
    if (random.nextDouble() < difficulty.errorRate) {
        return if (random.nextBoolean()) SnakeBotAction.LEFT else SnakeBotAction.RIGHT
    }
    return snakeBotPreferredAction(
        head, dir, food, bodies,
        avoidWalls = difficulty != BotDifficulty.EASY,
        avoidBodies = difficulty == BotDifficulty.HARD
    )
}

/**
 * G5 Snake (SPEC §3). Pure Kotlin — no Android imports.
 * Shared arena, 2–4 snakes. Each snake moves forward automatically at a
 * fixed speed (same for all); TURN LEFT / TURN RIGHT rotate 90°.
 * Eating food grows +1 segment, +1 point. Wall / own body / other body = out.
 * Last alive wins; same-frame deaths rank by points (§3 G5).
 *
 * Food spawn rules (§3 G5, F4): never within 1 cell of any snake's head,
 * never in a corner pocket. Same rules for bots and humans.
 */
class SnakeLogic(
    val playerCount: Int,
    val initialLength: Int = 3,
    private val random: java.util.Random = java.util.Random()
) : GameEngine {

    companion object {
        const val COLS = 24
        const val ROWS = 16
        /** One grid step every 150 ms — same speed for every snake. */
        const val STEP_MS = 150L
    }

    /** Directions: 0 = up, 1 = right, 2 = down, 3 = left. */
    private data class Snake(
        val cells: ArrayDeque<Pair<Int, Int>>,
        var dir: Int,
        var pendingDir: Int,
        var alive: Boolean = true,
        var points: Int = 0
    )

    private val snakes: List<Snake>
    private var accumulatorMs = 0L

    /** Current food cell. */
    var food: Pair<Int, Int> = 0 to 0
        private set

    init {
        require(playerCount in 2..4)
        // Symmetric starts: P1 left moving right, P2 right moving left,
        // P3 top moving down, P4 bottom moving up. Equal distances, no advantage.
        val starts = listOf(
            Triple(5, ROWS / 2, 1),
            Triple(COLS - 1 - 5, ROWS / 2, 3),
            Triple(COLS / 2, 4, 2),
            Triple(COLS / 2, ROWS - 1 - 4, 0)
        )
        snakes = (0 until playerCount).map { i ->
            val (sx, sy, d) = starts[i]
            val cells = ArrayDeque<Pair<Int, Int>>()
            // Body trails behind the head, opposite the movement direction.
            val dx = when (d) { 1 -> -1; 3 -> 1; else -> 0 }
            val dy = when (d) { 0 -> 1; 2 -> -1; else -> 0 }
            for (k in 0 until initialLength) cells += (sx + dx * k) to (sy + dy * k)
            Snake(cells, d, d)
        }
        spawnFood()
    }

    fun head(player: Int): Pair<Int, Int> = snakes[player].cells.first()
    /** Current movement direction (0 up, 1 right, 2 down, 3 left) — the
     * bot driver reads this instead of deriving it from the body. */
    fun direction(player: Int): Int = snakes[player].dir
    fun length(player: Int): Int = snakes[player].cells.size
    fun points(player: Int): Int = snakes[player].points
    fun isAlive(player: Int): Boolean = snakes[player].alive
    fun cells(player: Int): List<Pair<Int, Int>> = snakes[player].cells.toList()

    /** Turn 90° left (from the CURRENT direction; a second turn before the
     * next step re-computes from the current direction, never from pending). */
    fun turnLeft(player: Int) {
        val s = snakes[player]
        if (!s.alive) return
        s.pendingDir = (s.dir + 3) % 4
    }

    /** Turn 90° right. A 180° reversal is impossible (only 90° turns exist). */
    fun turnRight(player: Int) {
        val s = snakes[player]
        if (!s.alive) return
        s.pendingDir = (s.dir + 1) % 4
    }

    /** Test/debug helper: place the food at an exact cell. */
    fun setFood(x: Int, y: Int) {
        food = x to y
    }

    /** Spawn food under the §3 rules (not near a head, not in a corner). */
    fun spawnFood() {
        val heads = snakes.filter { it.alive }.map { it.cells.first() }
        var guard = 0
        while (true) {
            val x = random.nextInt(COLS)
            val y = random.nextInt(ROWS)
            val inCorner = (x == 0 || x == COLS - 1) && (y == 0 || y == ROWS - 1)
            val nearHead = heads.any { (hx, hy) ->
                maxOf(kotlin.math.abs(x - hx), kotlin.math.abs(y - hy)) <= 1
            }
            val onBody = snakes.any { (x to y) in it.cells }
            if (!inCorner && !nearHead && !onBody || guard++ > 500) {
                food = x to y
                return
            }
        }
    }

    override fun tick(dtMs: Long) {
        if (isFinished) return
        accumulatorMs += dtMs
        while (accumulatorMs >= STEP_MS && !isFinished) {
            accumulatorMs -= STEP_MS
            step()
        }
    }

    private fun step() {
        // 1. Compute every snake's new head (simultaneous — same-frame deaths).
        val newHeads = arrayOfNulls<Pair<Int, Int>>(playerCount)
        for (i in 0 until playerCount) {
            val s = snakes[i]
            if (!s.alive) continue
            s.dir = s.pendingDir
            val (hx, hy) = s.cells.first()
            val nx = hx + when (s.dir) { 1 -> 1; 3 -> -1; else -> 0 }
            val ny = hy + when (s.dir) { 0 -> -1; 2 -> 1; else -> 0 }
            newHeads[i] = nx to ny
        }
        // 2. Resolve deaths: wall, own body (tail vacates, so it is excluded),
        //    another snake's body, or a head-on meeting (both die).
        val dead = BooleanArray(playerCount)
        for (i in 0 until playerCount) {
            val head = newHeads[i] ?: continue
            val (nx, ny) = head
            if (nx !in 0 until COLS || ny !in 0 until ROWS) { dead[i] = true; continue }
            for (j in 0 until playerCount) {
                if (!snakes[j].alive) continue
                val body = snakes[j].cells
                // The tail cell vacates this step (unless the snake just ate).
                val bodyToCheck = if (newHeads[j] == food) body else body.dropLast(1)
                if (head in bodyToCheck) { dead[i] = true; break }
            }
            // Head-on: two new heads on the same cell.
            for (j in i + 1 until playerCount) {
                if (newHeads[j] == head) { dead[i] = true; dead[j] = true }
            }
        }
        // 3. Move survivors; eating grows the snake and scores a point.
        for (i in 0 until playerCount) {
            val s = snakes[i]
            if (!s.alive) continue
            if (dead[i]) { s.alive = false; continue }
            val head = newHeads[i]!!
            s.cells.addFirst(head)
            if (head == food) {
                s.points++
                spawnFood()
            } else {
                s.cells.removeLast()
            }
        }
    }

    /** No frozen start (§5.1): a living snake can act from frame 0. */
    override fun canAct(playerIndex: Int): Boolean = snakes[playerIndex].alive && !isFinished

    override val isFinished: Boolean
        get() = snakes.count { it.alive } <= 1

    override val result: MatchResult?
        get() = if (!isFinished) null else {
            val scores = snakes.map { snake ->
                // Survival bonus +5 for the match win (§3 G5); points are pellets.
                snake.points + if (snake.alive) 5 else 0
            }
            MatchResult.fromScores(GameId.SNAKE, scores)
        }
}
