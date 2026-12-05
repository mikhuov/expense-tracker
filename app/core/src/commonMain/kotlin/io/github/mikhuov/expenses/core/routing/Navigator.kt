package io.github.mikhuov.expenses.core.routing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class NavigationState(
    val tab: MainTab = MainTab.Home,
    internal val stacks: Map<MainTab, List<Route>> = MainTab.entries.associateWith { listOf(it.root) },
    val sheet: Route? = null,
    val direction: NavigationDirection = NavigationDirection.Root,
) {
    val stack: List<Route> get() = stacks.getValue(tab)
    val current: Route get() = stack.last()
    val canGoBack: Boolean get() = sheet != null || stack.size > 1
}

class Navigator {
    private val mutableState = MutableStateFlow(NavigationState())
    val state: StateFlow<NavigationState> = mutableState.asStateFlow()

    fun push(route: Route) {
        mutableState.update { it.withStack(it.stack + route, NavigationDirection.Forward) }
    }

    fun back(): Boolean {
        val current = mutableState.value
        if (current.sheet != null) {
            dismissSheet()
            return true
        }
        if (current.stack.size <= 1) return false
        setDepth(current.stack.size - 1)
        return true
    }

    fun setDepth(depth: Int) {
        mutableState.update { current ->
            val isShorter = depth >= 1 && depth < current.stack.size
            if (isShorter) current.withStack(current.stack.take(depth), NavigationDirection.Back) else current
        }
    }

    fun selectTab(tab: MainTab) {
        mutableState.update { current ->
            if (current.tab != tab) return@update current.copy(tab = tab, direction = NavigationDirection.Tab)
            if (current.stack.size == 1) return@update current
            current.withStack(listOf(tab.root), NavigationDirection.Back)
        }
    }

    fun present(route: Route) {
        mutableState.update { it.copy(sheet = route, direction = NavigationDirection.Sheet) }
    }

    fun dismissSheet() {
        mutableState.update { it.copy(sheet = null, direction = NavigationDirection.Sheet) }
    }
}

private fun NavigationState.withStack(stack: List<Route>, direction: NavigationDirection): NavigationState =
    copy(stacks = stacks + (tab to stack), direction = direction)
