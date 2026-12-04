package com.aistudio.familygames

import com.aistudio.familygames.engine.MultiTouchTracker
import com.aistudio.familygames.engine.ZoneRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC §8.1 — 4 simultaneous pointer streams tracked independently
 * (instrumented; the tracker is pure Kotlin, so this also runs as a
 * device-side regression check for F3/F5).
 * A real on-device 4-finger probe on Ali's phone is still the QA check
 * (BUILD-1.0.0.md) — this test proves the assignment logic, not the screen.
 */
class MultiTouchProbeTest {

    private fun tracker() = MultiTouchTracker(
        listOf(
            ZoneRect(0f, 0f, 500f, 500f),
            ZoneRect(500f, 0f, 1000f, 500f),
            ZoneRect(0f, 500f, 500f, 1000f),
            ZoneRect(500f, 500f, 1000f, 1000f)
        )
    )

    @Test
    fun fourSimultaneousPointers_eachKeepsItsOwnZone() {
        val t = tracker()
        assertEquals(0, t.onDown(11, 100f, 100f))
        assertEquals(1, t.onDown(22, 600f, 100f))
        assertEquals(2, t.onDown(33, 100f, 600f))
        assertEquals(3, t.onDown(44, 600f, 600f))
        assertEquals(4, t.activeCount)
        assertTrue(t.allZonesActive())
        // Moves keep the zone claimed on down, even across a boundary.
        assertEquals(0, t.onMove(11))
        assertEquals(3, t.onMove(44))
    }

    @Test
    fun pointerLift_releasesOnlyItsOwnZone() {
        val t = tracker()
        t.onDown(11, 100f, 100f)
        t.onDown(22, 600f, 100f)
        assertEquals(0, t.onUp(11))
        assertEquals(1, t.activeCount)
        assertEquals(1, t.zoneOf(22))
        assertEquals(null, t.zoneOf(11))
    }

    @Test
    fun downOutsideAnyZone_isNotTracked() {
        val t = tracker()
        assertEquals(null, t.onDown(99, 2000f, 2000f))
        assertEquals(0, t.activeCount)
    }
}
