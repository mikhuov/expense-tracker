package io.github.mikhuov.expenses.features.mascot

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.insights.InsightsApi
import io.github.mikhuov.expenses.core.insights.Quip
import io.github.mikhuov.expenses.core.mascot.MascotArt
import io.github.mikhuov.expenses.core.mascot.MascotFrame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

const val MASCOT_GAP_MS = 10_000L
const val MASCOT_BUBBLE_MS = 10_000L
const val MASCOT_CHARACTER_MS = 38L
const val MASCOT_HOLD_MS = 3_000L
const val MASCOT_QUIET_MS = 600_000L
private const val FRAME_MS = 33L
private const val TALK_STEP_MS = 115L
private const val BLINK_EVERY_MS = 3_400L
private const val BLINK_MS = 180L
private val TALK_PATTERN = listOf(0.15f, 0.6f, 1f, 0.5f, 0.85f, 0.25f, 1f, 0.45f, 0.7f, 0.2f, 0.9f, 0.4f)

data class MascotState(
    val faceVisible: Boolean = false,
    val bubbleVisible: Boolean = false,
    val text: String = "",
    val shownCharacters: Int = 0,
    val frame: MascotFrame = MascotArt.angledFrame(mouthOpen = 0f, blink = 0f),
)

class MascotModel(
    private val api: InsightsApi,
    isOnHome: Flow<Boolean>,
    private val locale: () -> AppLocale,
    scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(MascotState())
    val state: StateFlow<MascotState> = mutableState.asStateFlow()
    private val saidQuipIds = mutableSetOf<String>()
    private var clockMs = 0L
    private var skipTyping = false

    init {
        scope.launch {
            isOnHome.distinctUntilChanged().collectLatest { onHome ->
                if (onHome) liveOnHome() else leave()
            }
        }
    }

    fun onTap() {
        val current = mutableState.value
        if (!current.bubbleVisible) return
        if (current.shownCharacters < current.text.length) {
            skipTyping = true
            return
        }
        mutableState.update { it.copy(bubbleVisible = false) }
    }

    private suspend fun liveOnHome() {
        mutableState.update { it.copy(faceVisible = true) }
        var waitMs = MASCOT_GAP_MS
        try {
            while (true) {
                idle(waitMs)
                val quip = newQuip()
                if (quip == null) {
                    waitMs = MASCOT_QUIET_MS
                    continue
                }
                say(quip)
                waitMs = MASCOT_GAP_MS
            }
        } finally {
            leave()
        }
    }

    private suspend fun newQuip(): Quip? {
        val quip = when (val result = api.nextQuip(locale())) {
            is ApiResult.Success -> result.value
            is ApiResult.Refused, ApiResult.Unavailable -> null
        }
        if (quip == null || !saidQuipIds.add(quip.id)) return null
        return quip
    }

    private suspend fun idle(durationMs: Long) {
        var elapsed = 0L
        while (elapsed < durationMs) {
            drawFrame(mouthOpen = 0f)
            elapsed += nextFrame()
        }
    }

    private suspend fun say(quip: Quip) {
        skipTyping = false
        mutableState.update { it.copy(bubbleVisible = true, text = quip.text, shownCharacters = 0) }
        val visibleMs = maxOf(MASCOT_BUBBLE_MS, quip.text.length * MASCOT_CHARACTER_MS + MASCOT_HOLD_MS)
        var elapsed = 0L
        while (elapsed < visibleMs && mutableState.value.bubbleVisible) {
            val typed = (elapsed / MASCOT_CHARACTER_MS).toInt().coerceAtMost(quip.text.length)
            val shown = if (skipTyping) quip.text.length else typed
            val isTyping = shown < quip.text.length
            mutableState.update { it.copy(shownCharacters = shown) }
            drawFrame(mouthOpen = if (isTyping) mouthAt(elapsed) else 0f)
            elapsed += nextFrame()
        }
        mutableState.update { it.copy(bubbleVisible = false) }
    }

    private fun drawFrame(mouthOpen: Float) {
        val frame = MascotArt.angledFrame(mouthOpen = mouthOpen, blink = blinkAt(clockMs))
        mutableState.update { it.copy(frame = frame) }
    }

    private suspend fun nextFrame(): Long {
        delay(FRAME_MS)
        clockMs += FRAME_MS
        return FRAME_MS
    }

    private fun leave() {
        mutableState.update { it.copy(faceVisible = false, bubbleVisible = false) }
    }
}

internal fun mouthAt(elapsedMs: Long): Float {
    val step = (elapsedMs / TALK_STEP_MS).toInt()
    val within = (elapsedMs % TALK_STEP_MS).toFloat() / TALK_STEP_MS
    val from = TALK_PATTERN[step % TALK_PATTERN.size]
    val to = TALK_PATTERN[(step + 1) % TALK_PATTERN.size]
    return from + (to - from) * within
}

internal fun blinkAt(clockMs: Long): Float {
    val sinceBlink = clockMs % BLINK_EVERY_MS
    if (clockMs < BLINK_EVERY_MS || sinceBlink > BLINK_MS) return 0f
    val half = BLINK_MS / 2f
    return 1f - abs(sinceBlink - half) / half
}
