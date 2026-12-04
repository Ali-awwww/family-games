package com.aistudio.familygames.engine

/**
 * Per-PointerId multi-touch tracking (SPEC §3, §8.1).
 * Pure Kotlin: the UI feeds raw pointer events (id + position); this helper
 * decides which player zone each pointer belongs to and keeps it there until
 * the pointer lifts. No pointer is ever dropped or reassigned mid-touch
 * (F3/F5 regression risk — 4 simultaneous touches tracked independently).
 *
 * The Compose side uses Modifier.pointerInput + awaitPointerEvent
 * (developer.android.com/develop/ui/compose/touch-input/pointer-input/
 * understand-gestures) and maps each PointerEventChange.id to the Int id
 * passed here. PointerId itself is verified at build time (RESEARCH §5.5);
 * this class only depends on the Int identity, so it stays unit-testable.
 */
data class ZoneRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(x: Float, y: Float): Boolean =
        x >= left && x < right && y >= top && y < bottom
}

class MultiTouchTracker(private val zones: List<ZoneRect>) {

    /** pointerId -> player-zone index, for pointers currently down. */
    private val active = mutableMapOf<Int, Int>()

    /** A pointer went down: claim the zone under it (first touch wins a zone). */
    fun onDown(pointerId: Int, x: Float, y: Float): Int? {
        val zone = zones.indexOfFirst { it.contains(x, y) }.takeIf { it >= 0 } ?: return null
        active[pointerId] = zone
        return zone
    }

    /** A pointer moved: it keeps the zone it claimed on down, wherever it goes. */
    fun onMove(pointerId: Int): Int? = active[pointerId]

    /** A pointer lifted: release its zone. */
    fun onUp(pointerId: Int): Int? = active.remove(pointerId)

    /** Zone of a pointer, or null if the pointer is not tracked. */
    fun zoneOf(pointerId: Int): Int? = active[pointerId]

    /** Number of pointers currently down. */
    val activeCount: Int get() = active.size

    /** True when every zone in [zones] has at least one pointer down. */
    fun allZonesActive(): Boolean = zones.indices.all { zone -> zone in active.values }
}
