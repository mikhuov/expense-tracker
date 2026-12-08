package io.github.mikhuov.expenses.features

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.insights.FakeInsightsApi
import io.github.mikhuov.expenses.core.insights.InsightsApi
import io.github.mikhuov.expenses.core.insights.Quip
import io.github.mikhuov.expenses.core.mascot.MascotArt
import io.github.mikhuov.expenses.features.mascot.MASCOT_BUBBLE_MS
import io.github.mikhuov.expenses.features.mascot.MASCOT_CHARACTER_MS
import io.github.mikhuov.expenses.features.mascot.MASCOT_GAP_MS
import io.github.mikhuov.expenses.features.mascot.MascotModel
import io.github.mikhuov.expenses.features.mascot.mouthAt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val MARGIN_MS = 500L

private class SameQuipEveryTime : InsightsApi {
    var requests = 0

    override suspend fun nextQuip(locale: AppLocale): ApiResult<Quip?> {
        requests += 1
        return ApiResult.Success(Quip(id = "today", text = "Only once."))
    }
}

class MascotModelTest {
    private val quips = FakeInsightsApi.SEEDED_QUIPS

    @Test
    fun theFaceIsThereAtOnceAndTheBubbleComesAfterTheGap() = runTest {
        val model = MascotModel(FakeInsightsApi(), MutableStateFlow(true), { AppLocale.En }, backgroundScope)

        advanceTimeBy(MARGIN_MS)
        assertTrue(model.state.value.faceVisible)
        assertFalse(model.state.value.bubbleVisible)

        advanceTimeBy(MASCOT_GAP_MS)
        assertTrue(model.state.value.bubbleVisible)
        assertEquals(quips[0], model.state.value.text)
    }

    @Test
    fun theTextIsTypedOutLetterByLetter() = runTest {
        val model = MascotModel(FakeInsightsApi(), MutableStateFlow(true), { AppLocale.En }, backgroundScope)
        advanceTimeBy(MASCOT_GAP_MS + MARGIN_MS)
        val early = model.state.value.shownCharacters
        assertTrue(early > 0)
        assertTrue(early < quips[0].length)

        advanceTimeBy(quips[0].length * MASCOT_CHARACTER_MS)
        assertEquals(quips[0].length, model.state.value.shownCharacters)
    }

    @Test
    fun theBubbleLeavesAndTheNextQuipTakesItsTurn() = runTest {
        val model = MascotModel(FakeInsightsApi(), MutableStateFlow(true), { AppLocale.En }, backgroundScope)
        advanceTimeBy(MASCOT_GAP_MS + MASCOT_BUBBLE_MS + MARGIN_MS)
        assertTrue(model.state.value.faceVisible)
        assertFalse(model.state.value.bubbleVisible)

        advanceTimeBy(MASCOT_GAP_MS)
        assertTrue(model.state.value.bubbleVisible)
        assertEquals(quips[1], model.state.value.text)
    }

    @Test
    fun theFirstTapFinishesTheTextAndTheSecondClosesTheBubble() = runTest {
        val model = MascotModel(FakeInsightsApi(), MutableStateFlow(true), { AppLocale.En }, backgroundScope)
        advanceTimeBy(MASCOT_GAP_MS + MARGIN_MS)

        model.onTap()
        advanceTimeBy(MARGIN_MS)
        assertTrue(model.state.value.bubbleVisible)
        assertEquals(quips[0].length, model.state.value.shownCharacters)

        model.onTap()
        assertFalse(model.state.value.bubbleVisible)
        assertTrue(model.state.value.faceVisible)
    }

    @Test
    fun leavingHomeHidesTheFaceAndTheBubble() = runTest {
        val onHome = MutableStateFlow(true)
        val model = MascotModel(FakeInsightsApi(), onHome, { AppLocale.En }, backgroundScope)
        advanceTimeBy(MASCOT_GAP_MS + MARGIN_MS)

        onHome.value = false
        advanceTimeBy(MARGIN_MS)
        assertFalse(model.state.value.faceVisible)
        assertFalse(model.state.value.bubbleVisible)
    }

    @Test
    fun aQuipAlreadySaidIsNotRepeatedAndTheFaceGoesQuiet() = runTest {
        val api = SameQuipEveryTime()
        val model = MascotModel(api, MutableStateFlow(true), { AppLocale.En }, backgroundScope)
        advanceTimeBy(MASCOT_GAP_MS + MARGIN_MS)
        assertTrue(model.state.value.bubbleVisible)

        advanceTimeBy(MASCOT_BUBBLE_MS + MASCOT_GAP_MS + MARGIN_MS)
        assertFalse(model.state.value.bubbleVisible)
        assertEquals(2, api.requests)

        advanceTimeBy(MASCOT_GAP_MS * 3)
        assertFalse(model.state.value.bubbleVisible)
        assertEquals(2, api.requests)
    }

    @Test
    fun speechHoldsEachMouthDrawingUntilTheNextBeatAndLoops() {
        assertEquals(MascotArt.RESTING_MOUTH, mouthAt(0))
        assertEquals(1, mouthAt(160))
        assertEquals(1, mouthAt(319))
        assertEquals(3, mouthAt(700))
        assertEquals(MascotArt.RESTING_MOUTH, mouthAt(4_000))
        assertEquals(mouthAt(700), mouthAt(4_100 + 700))
    }

    @Test
    fun eachMouthIsItsOwnDrawing() {
        val resting = MascotArt.frame(mouth = MascotArt.RESTING_MOUTH, blink = 0f)
        val wide = MascotArt.frame(mouth = 3, blink = 0f)
        assertNotEquals(resting.mouth, wide.mouth)
        assertEquals(74f, wide.mouth.first().x)
        assertEquals(resting.eyeInk, wide.eyeInk)
    }

    @Test
    fun aBlinkSquashesTheEyesButNotTheMouth() {
        val open = MascotArt.frame(mouth = MascotArt.RESTING_MOUTH, blink = 0f)
        val shut = MascotArt.frame(mouth = MascotArt.RESTING_MOUTH, blink = 1f)
        assertNotEquals(open.eyeWhites, shut.eyeWhites)
        assertEquals(open.mouthInk, shut.mouthInk)
    }

    @Test
    fun theSameBlinkStepReusesItsDrawing() {
        val first = MascotArt.frame(mouth = MascotArt.RESTING_MOUTH, blink = 0.5f)
        val again = MascotArt.frame(mouth = 2, blink = 0.51f)
        assertSame(first.eyeInk, again.eyeInk)
        assertSame(first.pupilInk, again.pupilInk)
    }
}
