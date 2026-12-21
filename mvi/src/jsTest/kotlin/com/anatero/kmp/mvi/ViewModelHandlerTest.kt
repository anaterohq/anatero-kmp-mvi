package com.anatero.kmp.mvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelHandlerTest {
    private data class CountState(val count: Int = 0, val loaded: Int? = null)

    private class CountViewModel(private val source: MutableStateFlow<Int>) : MVIViewModel<CountState, Unit>() {
        var loading = false
        var cleared = false

        init {
            addCloseable(AutoCloseable { cleared = true })
        }

        override fun initialState() = CountState()
        override fun load() = source
            .onStart { loading = true }
            .onCompletion { loading = false }
            .onEach { n -> update { copy(loaded = n) } }

        override fun handleEvent(event: Unit) = update { copy(count = count + 1) }
    }

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun subscribingRunsLoadAndTheStateStaysOneObjectUntilItChanges() {
        val source = MutableStateFlow(7)
        val viewModel = CountViewModel(source)
        val handler = viewModelHandler { viewModel }
        assertEquals(false, viewModel.loading)

        var changes = 0
        val stop = handler.subscribe { changes++ }
        assertTrue(viewModel.loading)
        assertEquals(7, handler.getState().loaded)
        assertSame(handler.getState(), handler.getState())

        handler.dispatch(Unit)
        assertEquals(1, handler.getState().count)
        assertTrue(changes >= 1)
        stop()
    }

    @Test
    fun disposeClearsTheViewModel() {
        val viewModel = CountViewModel(MutableStateFlow(0))
        val handler = viewModelHandler { viewModel }
        handler.subscribe {}
        handler.dispose()
        assertTrue(viewModel.cleared)
    }
}
