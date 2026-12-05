package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.routing.MainTab
import io.github.mikhuov.expenses.core.routing.NavigationDirection
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavigatorTest {
    @Test
    fun pushGoesForwardAndBackReturnsToTheRoot() {
        val navigator = Navigator()
        navigator.selectTab(MainTab.Settings)
        navigator.push(Route.Types)
        assertEquals(Route.Types, navigator.state.value.current)
        assertEquals(NavigationDirection.Forward, navigator.state.value.direction)

        assertTrue(navigator.back())
        assertEquals(Route.Settings, navigator.state.value.current)
        assertEquals(NavigationDirection.Back, navigator.state.value.direction)
    }

    @Test
    fun backAtATabRootIsNotHandled() {
        assertFalse(Navigator().back())
    }

    @Test
    fun eachTabKeepsItsOwnStack() {
        val navigator = Navigator()
        navigator.selectTab(MainTab.Settings)
        navigator.push(Route.Types)
        navigator.selectTab(MainTab.Home)
        assertEquals(Route.Home, navigator.state.value.current)
        assertEquals(NavigationDirection.Tab, navigator.state.value.direction)

        navigator.selectTab(MainTab.Settings)
        assertEquals(Route.Types, navigator.state.value.current)
    }

    @Test
    fun selectingTheCurrentTabReturnsToItsRoot() {
        val navigator = Navigator()
        navigator.selectTab(MainTab.Settings)
        navigator.push(Route.Types)
        navigator.selectTab(MainTab.Settings)
        assertEquals(listOf<Route>(Route.Settings), navigator.state.value.stack)
    }

    @Test
    fun backClosesASheetBeforeLeavingTheScreen() {
        val navigator = Navigator()
        navigator.selectTab(MainTab.Settings)
        navigator.push(Route.Types)
        navigator.present(Route.ExpenseNew)

        assertTrue(navigator.back())
        assertNull(navigator.state.value.sheet)
        assertEquals(Route.Types, navigator.state.value.current)
    }

    @Test
    fun setDepthOnlyEverShortensTheStack() {
        val navigator = Navigator()
        navigator.push(Route.Types)
        navigator.setDepth(5)
        assertEquals(2, navigator.state.value.stack.size)
        navigator.setDepth(1)
        assertEquals(listOf<Route>(Route.Home), navigator.state.value.stack)
    }
}
