package io.github.mikhuov.expenses.core.mascot

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val SAMPLES_PER_CURVE = 48
private const val INK_SPACING = 4f
private const val MIN_INK_POINTS = 16
private const val TANGENT_REACH = 0.7f
private const val FULL_WOBBLE_LENGTH = 160f
private const val BROAD_WAVE_LENGTH = 60f
private const val FINE_WAVE_LENGTH = 28f
private const val BROAD_WOBBLE = 0.43f
private const val FINE_WOBBLE = 0.19f
private const val SLOW_PRESSURE = 0.19f
private const val QUICK_PRESSURE = 0.08f
private const val SMOOTHING = 6f

private data class Point(val x: Float, val y: Float)

private class Guide(segments: List<PathSegment>) {
    val closed = segments.lastOrNull()?.kind == SegmentKind.Close
    private val points = flatten(segments)
    private val distances = points.zipWithNext { from, to -> hypot(to.x - from.x, to.y - from.y) }
        .runningFold(0f) { total, step -> total + step }
    val length = distances.last()

    fun pointAt(distance: Float): Point {
        val along = if (closed) (distance % length + length) % length else distance.coerceIn(0f, length)
        val index = distances.indexOfFirst { it >= along }.coerceAtLeast(1)
        val start = distances[index - 1]
        val step = distances[index] - start
        val amount = if (step == 0f) 0f else (along - start) / step
        val from = points[index - 1]
        val to = points[index]
        return Point(from.x + (to.x - from.x) * amount, from.y + (to.y - from.y) * amount)
    }
}

private fun flatten(segments: List<PathSegment>): List<Point> {
    val points = mutableListOf<Point>()
    var start = Point(0f, 0f)
    segments.forEach { segment ->
        when (segment.kind) {
            SegmentKind.Move -> start = Point(segment.x, segment.y).also { points += it }
            SegmentKind.Line -> points += Point(segment.x, segment.y)
            SegmentKind.Cubic -> points += curveSamples(points.last(), segment)
            SegmentKind.Close -> points += start
        }
    }
    return points
}

private fun curveSamples(from: Point, curve: PathSegment): List<Point> = (1..SAMPLES_PER_CURVE).map { step ->
    val progress = step.toFloat() / SAMPLES_PER_CURVE
    val remaining = 1 - progress
    val startWeight = remaining * remaining * remaining
    val firstControlWeight = 3 * remaining * remaining * progress
    val secondControlWeight = 3 * remaining * progress * progress
    val endWeight = progress * progress * progress
    Point(
        startWeight * from.x + firstControlWeight * curve.x1 + secondControlWeight * curve.x2 + endWeight * curve.x,
        startWeight * from.y + firstControlWeight * curve.y1 + secondControlWeight * curve.y2 + endWeight * curve.y,
    )
}

private fun catmullRomLoop(points: List<Point>): List<PathSegment> {
    val count = points.size
    val curves = points.indices.map { index ->
        val before = points[(index + count - 1) % count]
        val from = points[index]
        val to = points[(index + 1) % count]
        val after = points[(index + 2) % count]
        PathSegment(
            kind = SegmentKind.Cubic,
            x1 = from.x + (to.x - before.x) / SMOOTHING,
            y1 = from.y + (to.y - before.y) / SMOOTHING,
            x2 = to.x - (after.x - from.x) / SMOOTHING,
            y2 = to.y - (after.y - from.y) / SMOOTHING,
            x = to.x,
            y = to.y,
        )
    }
    return listOf(PathSegment(SegmentKind.Move, x = points[0].x, y = points[0].y)) + curves +
        PathSegment(SegmentKind.Close)
}

// The outline of a felt-tip line along the guide, filled even-odd. Its width swells and its centre wanders a
// little, always the same way for the same guide and seed, so the line looks drawn but never flickers.
internal fun ink(guide: List<PathSegment>, width: Float, seed: Float): List<PathSegment> {
    val measured = Guide(guide)
    val length = measured.length
    val count = max(MIN_INK_POINTS, ceil(length / INK_SPACING).toInt())
    val wobbleScale = min(1f, length / FULL_WOBBLE_LENGTH)
    val broadCycles = (length / BROAD_WAVE_LENGTH).roundToInt().coerceIn(1, 5)
    val fineCycles = (length / FINE_WAVE_LENGTH).roundToInt().coerceIn(2, 11)
    val lastStep = if (measured.closed) count else count - 1
    val left = mutableListOf<Point>()
    val right = mutableListOf<Point>()
    repeat(count) { index ->
        val progress = index.toFloat() / lastStep
        val distance = progress * length
        val centre = measured.pointAt(distance)
        val before = measured.pointAt(distance - TANGENT_REACH)
        val after = measured.pointAt(distance + TANGENT_REACH)
        val magnitude = hypot(after.x - before.x, after.y - before.y).takeIf { it > 0f } ?: 1f
        val normalX = -(after.y - before.y) / magnitude
        val normalY = (after.x - before.x) / magnitude
        val phase = progress * PI.toFloat() * 2
        val wander = wobbleScale * (BROAD_WOBBLE * sin(phase * broadCycles + seed) + FINE_WOBBLE * sin(phase * fineCycles + seed))
        val radius = width / 2 * (1 + SLOW_PRESSURE * sin(phase * 3 + seed) + QUICK_PRESSURE * cos(phase * 7))
        left += Point(centre.x + normalX * (wander + radius), centre.y + normalY * (wander + radius))
        right += Point(centre.x + normalX * (wander - radius), centre.y + normalY * (wander - radius))
    }
    if (measured.closed) return catmullRomLoop(left) + catmullRomLoop(right.reversed())
    return catmullRomLoop(left + right.reversed())
}
