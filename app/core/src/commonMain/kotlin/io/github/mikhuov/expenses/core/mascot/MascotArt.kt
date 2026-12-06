package io.github.mikhuov.expenses.core.mascot

enum class SegmentKind { Move, Line, Cubic, Close }

data class PathSegment(
    val kind: SegmentKind,
    val x1: Float = 0f,
    val y1: Float = 0f,
    val x2: Float = 0f,
    val y2: Float = 0f,
    val x: Float = 0f,
    val y: Float = 0f,
)

data class MascotStroke(val path: List<PathSegment>, val width: Float)

data class MascotFrame(
    val eyeWhites: List<PathSegment>,
    val toothWhites: List<PathSegment>,
    val mouth: List<PathSegment>,
    val strokes: List<MascotStroke>,
)

internal fun parsePath(data: String): List<PathSegment> {
    val tokens = data.trim().split(Regex("\\s+"))
    val segments = mutableListOf<PathSegment>()
    var index = 0
    fun number(): Float = tokens[index++].toFloat()
    while (index < tokens.size) {
        when (val command = tokens[index++]) {
            "M" -> segments += PathSegment(SegmentKind.Move, x = number(), y = number())
            "L" -> segments += PathSegment(SegmentKind.Line, x = number(), y = number())
            "C" -> segments += PathSegment(SegmentKind.Cubic, number(), number(), number(), number(), number(), number())
            "Z" -> segments += PathSegment(SegmentKind.Close)
            else -> error("Unsupported path command $command")
        }
    }
    return segments
}

internal fun blend(from: List<PathSegment>, to: List<PathSegment>, amount: Float): List<PathSegment> =
    from.zip(to) { start, end ->
        PathSegment(
            kind = start.kind,
            x1 = mix(start.x1, end.x1, amount),
            y1 = mix(start.y1, end.y1, amount),
            x2 = mix(start.x2, end.x2, amount),
            y2 = mix(start.y2, end.y2, amount),
            x = mix(start.x, end.x, amount),
            y = mix(start.y, end.y, amount),
        )
    }

private fun mix(from: Float, to: Float, amount: Float): Float = from + (to - from) * amount

private fun List<PathSegment>.squashedTowards(centreY: Float, amount: Float): List<PathSegment> {
    val scale = 1f - amount * BLINK_DEPTH
    return map { segment ->
        if (segment.kind == SegmentKind.Close) segment
        else segment.copy(
            y1 = centreY + (segment.y1 - centreY) * scale,
            y2 = centreY + (segment.y2 - centreY) * scale,
            y = centreY + (segment.y - centreY) * scale,
        )
    }
}

private const val BLINK_DEPTH = 0.92f

private class MouthShape(mouth: String, teeth: String, whites: String) {
    val mouth = parsePath(mouth)
    val teeth = parsePath(teeth)
    val whites = parsePath(whites)
}

object MascotArt {
    const val VIEW_LEFT = 16f
    const val VIEW_TOP = 22f
    const val VIEW_WIDTH = 242f
    const val VIEW_HEIGHT = 222f

    private const val EYE_STROKE = 3.8f
    private const val PUPIL_STROKE = 4f
    private const val TEETH_STROKE = 3.3f
    private const val CHEEK_STROKE = 3.1f
    private const val LEFT_EYE_CENTRE_Y = 96f
    private const val RIGHT_EYE_CENTRE_Y = 79f

    private val leftEye = parsePath("M 76 54 C 99 50 116 68 117 91 C 119 116 103 135 79 137 C 54 139 35 124 34 104 C 32 82 48 59 76 54 Z")
    private val rightEye = parsePath("M 186 31 C 214 27 237 47 239 73 C 242 100 227 121 201 127 C 174 133 145 121 139 101 C 132 77 151 37 186 31 Z")
    private val leftPupil = parsePath("M 55 96 C 61 93 68 98 68 104 C 68 110 63 114 57 112 C 51 111 49 102 55 96 Z")
    private val rightPupil = parsePath("M 158 91 C 164 87 171 91 172 97 C 174 103 169 109 162 108 C 156 108 153 97 158 91 Z")
    private val cheek = parsePath("M 207 133 C 220 130 231 138 232 149")

    private val mouthShapes = listOf(
        MouthShape(
            mouth = "M 68 174 C 108 176 163 157 203 143 C 219 137 228 152 221 168 C 211 192 179 208 145 211 C 108 215 76 205 60 193 C 47 183 48 173 68 174 Z",
            teeth = "M 84 173 C 85 191 110 192 113 169 C 118 190 144 183 145 161 C 153 184 181 174 177 152",
            whites = "M 84 173 C 85 191 110 192 113 169 C 118 190 144 183 145 161 C 153 184 181 174 177 152 L 177 0 L 84 0 Z",
        ),
        MouthShape(
            mouth = "M 68 174 C 108 176 163 157 203 143 C 216 138 221 147 214 158 C 201 178 168 192 140 196 C 109 201 81 198 65 190 C 49 182 48 173 68 174 Z",
            teeth = "M 84 174 C 85 191 110 192 113 169 C 118 190 144 183 145 161 C 153 184 181 174 177 152",
            whites = "M 84 174 C 85 191 110 192 113 169 C 118 190 144 183 145 161 C 153 184 181 174 177 152 L 177 0 L 84 0 Z",
        ),
        MouthShape(
            mouth = "M 66 172 C 105 175 159 158 200 145 C 219 139 227 154 220 171 C 210 198 178 213 144 214 C 108 215 79 207 62 192 C 48 180 46.5 170.5 66 172 Z",
            teeth = "M 83 172 C 85 191 109 191 112 168 C 118 190 143 183 144 161 C 152 183 179 175 176 153",
            whites = "M 83 172 C 85 191 109 191 112 168 C 118 190 143 183 144 161 C 152 183 179 175 176 153 L 176 0 L 83 0 Z",
        ),
        MouthShape(
            mouth = "M 74 173 C 108 175 157 158 194 147 C 214 141 227 158 221 178 C 213 207 184 226 150 228 C 114 230 84 214 68 196 C 54 180 57 172 74 173 Z",
            teeth = "M 88 173 C 90 192 113 190 115 168 C 121 190 145 181 146 160 C 154 183 181 175 177 152",
            whites = "M 88 173 C 90 192 113 190 115 168 C 121 190 145 181 146 160 C 154 183 181 175 177 152 L 177 0 L 88 0 Z",
        ),
    )

    fun angledFrame(mouthOpen: Float, blink: Float): MascotFrame {
        val position = mouthOpen.coerceIn(0f, 1f) * (mouthShapes.size - 1)
        val lower = position.toInt().coerceAtMost(mouthShapes.size - 2)
        val amount = position - lower
        val from = mouthShapes[lower]
        val to = mouthShapes[lower + 1]
        val mouth = blend(from.mouth, to.mouth, amount)
        val teeth = blend(from.teeth, to.teeth, amount)

        val closed = blink.coerceIn(0f, 1f)
        val left = leftEye.squashedTowards(LEFT_EYE_CENTRE_Y, closed)
        val leftDot = leftPupil.squashedTowards(LEFT_EYE_CENTRE_Y, closed)
        val right = rightEye.squashedTowards(RIGHT_EYE_CENTRE_Y, closed)
        val rightDot = rightPupil.squashedTowards(RIGHT_EYE_CENTRE_Y, closed)

        return MascotFrame(
            eyeWhites = left + leftDot + right + rightDot,
            toothWhites = blend(from.whites, to.whites, amount),
            mouth = mouth,
            strokes = listOf(
                MascotStroke(left, EYE_STROKE),
                MascotStroke(right, EYE_STROKE),
                MascotStroke(leftDot, PUPIL_STROKE),
                MascotStroke(rightDot, PUPIL_STROKE),
                MascotStroke(mouth, EYE_STROKE),
                MascotStroke(teeth, TEETH_STROKE),
                MascotStroke(cheek, CHEEK_STROKE),
            ),
        )
    }
}
