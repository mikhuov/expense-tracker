package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.mascot.SegmentKind
import io.github.mikhuov.expenses.core.mascot.ink
import io.github.mikhuov.expenses.core.mascot.parsePath
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val LINE_WIDTH = 4f
private const val FURTHEST_FROM_LINE = 3.5f

class MascotInkTest {
    @Test
    fun aClosedShapeGetsARingAndAnOpenLineGetsOneOutline() {
        val ring = ink(parsePath("M 0 0 C 40 0 40 40 0 40 C -40 40 -40 0 0 0 Z"), LINE_WIDTH, seed = 1f)
        val stroke = ink(parsePath("M 0 0 C 30 0 70 0 100 0"), LINE_WIDTH, seed = 1f)
        assertEquals(2, ring.count { it.kind == SegmentKind.Move })
        assertEquals(1, stroke.count { it.kind == SegmentKind.Move })
    }

    @Test
    fun theOutlineStaysCloseToTheLineItFollows() {
        val outline = ink(parsePath("M 0 0 C 30 0 70 0 100 0"), LINE_WIDTH, seed = 1f)
        val ends = outline.filter { it.kind != SegmentKind.Close }
        assertTrue(ends.all { abs(it.y) < FURTHEST_FROM_LINE })
        assertTrue(ends.any { it.y > 1f } && ends.any { it.y < -1f })
    }

    @Test
    fun theSameGuideAlwaysGivesTheSameLine() {
        val guide = parsePath("M 0 0 C 30 0 70 0 100 0")
        assertEquals(ink(guide, LINE_WIDTH, seed = 1f), ink(guide, LINE_WIDTH, seed = 1f))
    }
}
