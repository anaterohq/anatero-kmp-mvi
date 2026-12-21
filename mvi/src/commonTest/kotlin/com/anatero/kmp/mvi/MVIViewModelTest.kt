package com.anatero.kmp.mvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MVIViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private data class CounterUiState(val count: Int = 0)

    private sealed interface CounterUiEvent {
        data object Add : CounterUiEvent
        data object Reload : CounterUiEvent
    }

    private class CounterViewModel : MVIViewModel<CounterUiState, CounterUiEvent>() {
        var initialStateCalls = 0
        var loads = 0
        var loading = false

        override fun initialState(): CounterUiState {
            initialStateCalls++
            return CounterUiState()
        }

        override fun load() = flow<Unit> {
            loads++
            loading = true
            update { copy(count = count + 10) }
            try {
                awaitCancellation()
            } finally {
                loading = false
            }
        }

        override fun handleEvent(event: CounterUiEvent) = when (event) {
            CounterUiEvent.Add -> update { copy(count = count + 1) }
            CounterUiEvent.Reload -> reload()
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun startsFromTheInitialState() {
        assertEquals(CounterUiState(0), CounterViewModel().uiState.value)
    }

    @Test
    fun eventsUpdateTheState() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        val screen = launch { viewModel.uiState.collect {} }
        runCurrent()
        viewModel.handleEvent(CounterUiEvent.Add)
        viewModel.handleEvent(CounterUiEvent.Add)
        runCurrent()
        assertEquals(12, viewModel.uiState.value.count)
        screen.cancel()
    }

    @Test
    fun initialStateIsCalledOnce() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        val screen = launch { viewModel.uiState.collect {} }
        runCurrent()
        viewModel.handleEvent(CounterUiEvent.Add)
        runCurrent()
        screen.cancel()
        assertEquals(1, viewModel.initialStateCalls)
    }

    @Test
    fun nothingLoadsUntilTheScreenCollects() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        viewModel.uiState
        advanceUntilIdle()
        assertEquals(0, viewModel.loads)
    }

    @Test
    fun collectingLoadsAndShowsWhatLoadWrote() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        val screen = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(1, viewModel.loads)
        assertEquals(10, viewModel.uiState.value.count)
        screen.cancel()
    }

    @Test
    fun loadStopsFiveSecondsAfterTheScreenLeavesAndRunsAgainWhenItReturns() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        val first = launch { viewModel.uiState.collect {} }
        runCurrent()
        first.cancel()
        advanceTimeBy(4_999)
        assertTrue(viewModel.loading)
        advanceTimeBy(2)
        assertFalse(viewModel.loading)

        val second = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(2, viewModel.loads)
        second.cancel()
    }

    @Test
    fun comingBackWithinFiveSecondsKeepsTheSameLoad() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        val first = launch { viewModel.uiState.collect {} }
        runCurrent()
        first.cancel()
        advanceTimeBy(3_000)
        val second = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertEquals(1, viewModel.loads)
        second.cancel()
    }

    @Test
    fun reloadRunsLoadAgain() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        val screen = launch { viewModel.uiState.collect {} }
        runCurrent()
        viewModel.handleEvent(CounterUiEvent.Reload)
        runCurrent()
        assertEquals(2, viewModel.loads)
        assertEquals(20, viewModel.uiState.value.count)
        screen.cancel()
    }
}
