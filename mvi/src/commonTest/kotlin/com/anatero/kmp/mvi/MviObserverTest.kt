package com.anatero.kmp.mvi

import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MviObserverTest {

    private val dispatcher = StandardTestDispatcher()
    private val seen = mutableListOf<String>()

    private val observer = object : MviObserver {
        override fun onCreated(viewModel: MVIViewModel<*, *>, state: Any?) { seen += "created $state" }
        override fun onState(viewModel: MVIViewModel<*, *>, old: Any?, new: Any?) { seen += "state $old -> $new" }
        override fun onLoadStarted(viewModel: MVIViewModel<*, *>) { seen += "load started" }
        override fun onLoadStopped(viewModel: MVIViewModel<*, *>, cause: Throwable?) {
            seen += "load stopped: " + when (cause) {
                null -> "completed"
                is CancellationException -> "cancelled"
                else -> cause.message
            }
        }
        override fun onCleared(viewModel: MVIViewModel<*, *>) { seen += "cleared" }
    }

    private sealed interface Event {
        data object Add : Event
        data object Same : Event
        data object Reload : Event
    }

    private class CounterViewModel(private val loading: Flow<*> = flow<Unit> { awaitCancellation() }) : MVIViewModel<Int, Event>() {
        override fun initialState() = 0
        override fun load() = loading
        override fun handleEvent(event: Event) = when (event) {
            Event.Add -> update { this + 1 }
            Event.Same -> update { this }
            Event.Reload -> reload()
        }
    }

    @OptIn(MviDiApi::class)
    private fun CounterViewModel.observed() = also { it.attachObserver(observer) }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun reportsTheFirstStateAndEachChange() {
        val viewModel = CounterViewModel().observed()
        viewModel.handleEvent(Event.Add)
        viewModel.handleEvent(Event.Same)
        viewModel.handleEvent(Event.Add)
        assertEquals(listOf("created 0", "state 0 -> 1", "state 1 -> 2"), seen)
    }

    @Test
    fun reportsLoadStartingAndStoppingWhenTheScreenLeaves() = runTest(dispatcher) {
        val viewModel = CounterViewModel().observed()
        val screen = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(listOf("created 0", "load started"), seen)
        screen.cancel()
        advanceTimeBy(5_001)
        assertEquals("load stopped: cancelled", seen.last())
    }

    @Test
    fun reportsReloadAsAStopAndAStart() = runTest(dispatcher) {
        val viewModel = CounterViewModel().observed()
        val screen = launch { viewModel.uiState.collect {} }
        runCurrent()
        viewModel.handleEvent(Event.Reload)
        runCurrent()
        assertEquals(listOf("created 0", "load started", "load stopped: cancelled", "load started"), seen)
        screen.cancel()
    }

    @Test
    fun reportsALoadThatCompletes() = runTest(dispatcher) {
        val viewModel = CounterViewModel(loading = flow<Unit> { }).observed()
        val screen = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(listOf("created 0", "load started", "load stopped: completed"), seen)
        screen.cancel()
    }

    @Test
    fun reportsTheViewModelLeaving() {
        val viewModel = CounterViewModel().observed()
        viewModel.handleEvent(Event.Add)
        ViewModelStore().apply { put("counter", viewModel) }.clear()
        assertEquals("cleared", seen.last())
    }

    @Test
    fun anObserverAttachedLateHearsTheStateAsItIs() {
        val viewModel = CounterViewModel()
        viewModel.handleEvent(Event.Add)
        viewModel.observed()
        viewModel.observed()
        viewModel.handleEvent(Event.Add)
        assertEquals(listOf("created 1", "state 1 -> 2"), seen)
    }

    @Test
    fun staysSilentWithoutAnObserver() {
        val viewModel = CounterViewModel()
        viewModel.handleEvent(Event.Add)
        ViewModelStore().apply { put("counter", viewModel) }.clear()
        assertTrue(seen.isEmpty())
    }
}
