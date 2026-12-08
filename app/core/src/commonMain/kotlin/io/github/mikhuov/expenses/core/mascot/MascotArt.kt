package io.github.mikhuov.expenses.core.mascot

import kotlin.math.roundToInt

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

// One drawing of the face, listed in painting order. The ink paths are outlines, filled even-odd.
data class MascotFrame(
    val pupils: List<PathSegment>,
    val eyeWhites: List<PathSegment>,
    val mouth: List<PathSegment>,
    val throat: List<PathSegment>,
    val uvula: List<PathSegment>,
    val toothWhites: List<PathSegment>,
    val eyeInk: List<PathSegment>,
    val mouthInk: List<PathSegment>,
    val pupilInk: List<PathSegment>,
    val teethInk: List<PathSegment>,
    val cheekInk: List<PathSegment>,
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

private fun List<PathSegment>.mapPoints(transform: (Float, Float) -> Pair<Float, Float>): List<PathSegment> = map { segment ->
    if (segment.kind == SegmentKind.Close) return@map segment
    val (x1, y1) = transform(segment.x1, segment.y1)
    val (x2, y2) = transform(segment.x2, segment.y2)
    val (x, y) = transform(segment.x, segment.y)
    PathSegment(segment.kind, x1, y1, x2, y2, x, y)
}

private fun List<PathSegment>.squashedTowards(centreY: Float, amount: Float): List<PathSegment> {
    val scale = 1f - amount * BLINK_DEPTH
    return mapPoints { x, y -> x to centreY + (y - centreY) * scale }
}

private fun List<PathSegment>.scaledAround(centreX: Float, centreY: Float, scale: Float): List<PathSegment> =
    mapPoints { x, y -> centreX + (x - centreX) * scale to centreY + (y - centreY) * scale }

// The teeth line is the lower edge of the tooth whites; the shape closes above it and is clipped to the mouth.
private fun List<PathSegment>.closedAbove(): List<PathSegment> =
    this + PathSegment(SegmentKind.Line, x = last().x) + PathSegment(SegmentKind.Line, x = first().x) +
        PathSegment(SegmentKind.Close)

private const val BLINK_DEPTH = 0.92f
// A blink is drawn from a few fixed steps, so each step's outlines are worked out once and reused.
private const val BLINK_STEPS = 8
private const val UVULA_SCALE = 0.72f

object MascotArt {
    const val VIEW_LEFT = -32f
    const val VIEW_TOP = -94f
    const val VIEW_WIDTH = 346f
    const val VIEW_HEIGHT = 394f
    // The marker body is this wide; Tokens.Size.Mascot gives its size on screen. The fog spills past it.
    const val BODY_WIDTH = 282f
    const val RESTING_MOUTH = 0

    // The marker is drawn squashed: y on screen is y * MARKER_SCALE_Y + MARKER_OFFSET_Y, its width included.
    const val MARKER_SCALE_Y = 0.9f
    const val MARKER_OFFSET_Y = 10f
    const val MARKER_WIDTH = 28f
    const val STREAK_WIDTH = 0.85f
    const val STREAK_OPACITY = 0.16f
    // Blurs are Gaussian standard deviations in drawing units.
    const val FOG_OPACITY = 0.13f
    const val FOG_BLUR = 11f
    const val FOG_TRAIL_WIDTH = 42f
    const val FOG_TRAIL_OPACITY = 0.15f
    const val FOG_TRAIL_BLUR = 7f
    const val HALO_WIDTH = 2.2f
    const val CHEEK_HALO_WIDTH = 1.6f
    const val UVULA_EDGE_WIDTH = 1.5f * UVULA_SCALE

    private const val EYE_INK = 4.6f
    private const val PUPIL_INK = 4f
    private const val MOUTH_INK = 4.5f
    private const val TEETH_INK = 3.2f
    private const val CHEEK_INK = 3.1f
    private const val LEFT_EYE_SEED = 0.4f
    private const val RIGHT_EYE_SEED = 1.9f
    private const val LEFT_PUPIL_SEED = 1f
    private const val RIGHT_PUPIL_SEED = 2f
    private const val MOUTH_SEED = 0.7f
    private const val TEETH_SEED = 1.5f
    private const val CHEEK_SEED = 0.8f
    private const val LEFT_EYE_CENTRE_Y = 96f
    private const val RIGHT_EYE_CENTRE_Y = 79f
    private const val UVULA_ANCHOR_X = 142f
    private const val UVULA_ANCHOR_Y = 176f

    val fog = parsePath(
        "M 39 15 C 27 3 35 -17 61 -26 C 96 -39 131 -32 162 -50 C 191 -68 224 -70 248 -58 C 216 -59 193 -38 164 -32 C 131 -24 110 -26 80 -8 C 61 3 53 12 39 15 Z " +
            "M 249 0 C 279 -2 292 18 287 38 C 283 58 263 64 270 87 C 276 108 291 115 289 139 C 287 157 270 169 256 174 C 268 153 269 140 258 123 C 242 99 247 83 255 63 C 263 44 274 23 249 0 Z " +
            "M 25 58 C 2 65 -9 83 0 106 C 6 124 23 132 14 150 C 3 174 -7 179 2 200 C 9 216 27 222 40 220 C 17 201 25 188 33 170 C 43 148 28 134 20 119 C 9 98 11 79 25 58 Z " +
            "M 257 205 C 281 214 283 235 262 248 C 236 264 201 253 177 268 C 148 286 112 281 80 275 C 58 270 44 282 31 274 C 49 253 73 254 97 259 C 126 264 142 267 171 250 C 194 236 224 244 246 230 C 258 222 264 217 257 205 Z",
    )
    val marker = parsePath(
        "M 242 -56 C 214 -47 203 -36 178 -34 C 150 -27 129 -13 105 -9 C 88 -4 71 10 55 12 C 88 14 112 6 142 12 C 171 15 195 7 225 9 C 239 10 250 6 257 6 " +
            "C 217 20 179 42 140 51 C 99 59 57 74 17 79 C 59 87 86 110 127 115 C 173 122 218 130 268 135 C 235 139 211 153 183 154 C 155 156 135 165 108 167 " +
            "C 76 170 60 172 14 174 C 60 175 100 193 143 198 C 182 203 223 207 262 208 C 231 224 211 221 189 232 C 163 242 143 241 117 248 C 92 253 71 262 49 265",
    )
    val streaks = parsePath(
        "M 67 5 C 98 -4 128 -15 157 -22 C 186 -32 211 -42 238 -51 M 78 13 C 119 11 151 9 188 10 C 215 10 238 6 250 7 " +
            "M 24 77 C 67 69 99 57 131 52 M 174 45 C 200 39 226 31 246 27 M 186 126 C 213 130 237 129 259 134 " +
            "M 25 174 C 62 168 90 170 113 165 M 204 151 C 222 149 241 147 262 142 M 62 263 C 86 256 106 252 126 245 " +
            "M 170 236 C 197 231 220 223 249 211",
    )

    private val leftEye = parsePath("M 76 54 C 99 50 116 68 117 91 C 119 116 103 135 79 137 C 54 139 35 124 34 104 C 32 82 48 59 76 54 Z")
    private val rightEye = parsePath("M 186 31 C 214 27 237 47 239 73 C 242 100 227 121 201 127 C 174 133 145 121 139 101 C 132 77 151 37 186 31 Z")
    private val leftPupil = parsePath("M 55 96 C 61 93 68 98 68 104 C 68 110 63 114 57 112 C 51 111 49 102 55 96 Z")
    private val rightPupil = parsePath("M 158 91 C 164 87 171 91 172 97 C 174 103 169 109 162 108 C 156 108 153 97 158 91 Z")
    private val cheekRim by lazy { ink(parsePath("M 207 133 C 220 130 231 138 232 149"), CHEEK_INK, CHEEK_SEED) }

    private class Eyes(closed: Float) {
        private val left = leftEye.squashedTowards(LEFT_EYE_CENTRE_Y, closed)
        private val right = rightEye.squashedTowards(RIGHT_EYE_CENTRE_Y, closed)
        private val leftDot = leftPupil.squashedTowards(LEFT_EYE_CENTRE_Y, closed)
        private val rightDot = rightPupil.squashedTowards(RIGHT_EYE_CENTRE_Y, closed)
        val pupils = leftDot + rightDot
        val whites = left + leftDot + right + rightDot
        val rims = ink(left, EYE_INK, LEFT_EYE_SEED) + ink(right, EYE_INK, RIGHT_EYE_SEED)
        val pupilRims = ink(leftDot, PUPIL_INK, LEFT_PUPIL_SEED) + ink(rightDot, PUPIL_INK, RIGHT_PUPIL_SEED)
    }

    // Each mouth is a whole drawing, swapped in on the beat and never blended with the next one.
    private class Mouth(outline: String, teeth: String, throat: String, uvula: String) {
        val outline = parsePath(outline)
        private val teethLine = parsePath(teeth)
        val throat = parsePath(throat)
        val uvula = parsePath(uvula).scaledAround(UVULA_ANCHOR_X, UVULA_ANCHOR_Y, UVULA_SCALE)
        val toothWhites = teethLine.closedAbove()
        val rim = ink(this.outline, MOUTH_INK, MOUTH_SEED)
        val teethRim = ink(teethLine, TEETH_INK, TEETH_SEED)
    }

    private val eyesByBlinkStep = List(BLINK_STEPS + 1) { step -> lazy { Eyes(closed = step.toFloat() / BLINK_STEPS) } }

    private val mouths by lazy {
        listOf(
            Mouth(
                outline = "M 68 174 C 108 176 163 157 203 143 C 219 137 228 152 221 168 C 211 192 179 208 145 211 C 108 215 76 205 60 193 C 47 183 48 173 68 174 Z",
                teeth = "M 84 173 C 85 191 110 192 113 169 C 118 190 144 183 145 161 C 153 184 181 174 177 152",
                throat = "M 99 161 C 122 150 151 146 168 150 C 186 157 191 179 178 199 C 162 218 130 220 111 205 C 96 194 89 173 99 161 Z",
                uvula = "M 137 158 C 140 168 137 181 135 190 C 133 198 139 203 145 200 C 152 198 152 192 148 185 C 144 177 146 166 147 156 Z",
            ),
            Mouth(
                outline = "M 68 174 C 108 176 163 157 203 143 C 216 138 221 147 214 158 C 201 178 168 192 140 196 C 109 201 81 198 65 190 C 49 182 48 173 68 174 Z",
                teeth = "M 84 174 C 85 191 110 192 113 169 C 118 190 144 183 145 161 C 153 184 181 174 177 152",
                throat = "M 102 161 C 123 151 150 147 166 151 C 182 158 180 179 166 191 C 148 204 125 202 111 193 C 99 185 94 171 102 161 Z",
                uvula = "M 137 158 C 140 169 138 178 136 185 C 134 191 139 195 145 193 C 151 191 150 186 147 181 C 144 174 146 165 147 156 Z",
            ),
            Mouth(
                outline = "M 66 172 C 105 175 159 158 200 145 C 219 139 227 154 220 171 C 210 198 178 213 144 214 C 108 215 79 207 62 192 C 48 180 46.5 170.5 66 172 Z",
                teeth = "M 83 172 C 85 191 109 191 112 168 C 118 190 143 183 144 161 C 152 183 179 175 176 153",
                throat = "M 100 160 C 123 150 152 148 170 153 C 188 165 189 187 175 203 C 158 220 130 221 112 205 C 97 192 91 172 100 160 Z",
                uvula = "M 138 159 C 140 170 137 182 136 192 C 135 200 141 205 147 201 C 153 197 152 191 148 184 C 145 176 146 166 148 157 Z",
            ),
            Mouth(
                outline = "M 74 173 C 108 175 157 158 194 147 C 214 141 227 158 221 178 C 213 207 184 226 150 228 C 114 230 84 214 68 196 C 54 180 57 172 74 173 Z",
                teeth = "M 88 173 C 90 192 113 190 115 168 C 121 190 145 181 146 160 C 154 183 181 175 177 152",
                throat = "M 107 159 C 130 148 151 147 169 154 C 190 167 192 194 177 215 C 163 233 132 235 114 217 C 97 201 95 173 107 159 Z",
                uvula = "M 139 158 C 141 174 138 188 136 199 C 135 207 143 211 149 206 C 155 201 152 195 149 187 C 146 177 148 165 149 156 Z",
            ),
        )
    }

    fun frame(mouth: Int, blink: Float): MascotFrame {
        val drawn = mouths[mouth.coerceIn(0, mouths.lastIndex)]
        val blinkStep = (blink.coerceIn(0f, 1f) * BLINK_STEPS).roundToInt()
        val eyes = eyesByBlinkStep[blinkStep].value
        return MascotFrame(
            pupils = eyes.pupils,
            eyeWhites = eyes.whites,
            mouth = drawn.outline,
            throat = drawn.throat,
            uvula = drawn.uvula,
            toothWhites = drawn.toothWhites,
            eyeInk = eyes.rims,
            mouthInk = drawn.rim,
            pupilInk = eyes.pupilRims,
            teethInk = drawn.teethRim,
            cheekInk = cheekRim,
        )
    }
}
