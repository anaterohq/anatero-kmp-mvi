package com.anatero.kmp.mvi.koin

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.anatero.kmp.mvi.MVIViewModel
import com.anatero.kmp.mvi.MviObserver
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class KoinMviViewModelTest {

    private class CounterViewModel : MVIViewModel<Int, Unit>() {
        override fun initialState() = 0
        override fun handleEvent(event: Unit) = update { this + 1 }
    }

    private class Recorder : MviObserver {
        val seen = mutableListOf<String>()
        override fun onCreated(viewModel: MVIViewModel<*, *>, state: Any?) {
            seen += "created $state"
        }
        override fun onState(viewModel: MVIViewModel<*, *>, old: Any?, new: Any?) {
            seen += "state $old -> $new"
        }
    }

    private val owner = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private fun shown(module: Module): CounterViewModel {
        lateinit var shown: CounterViewModel
        runComposeUiTest {
            setContent {
                KoinIsolatedContext(koinApplication { modules(module) }) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                        shown = koinMviViewModel()
                        shown.uiState.value
                    }
                }
            }
            waitForIdle()
        }
        return shown
    }

    @Test
    fun theViewModelReportsToTheObserverKoinHas() {
        val recorder = Recorder()
        val viewModel = shown(module {
            viewModelOf(::CounterViewModel)
            single<MviObserver> { recorder }
        })
        viewModel.handleEvent(Unit)
        assertEquals(listOf("created 0", "state 0 -> 1"), recorder.seen)
    }

    @Test
    fun withoutAnObserverTheScreenStillGetsItsViewModel() {
        val viewModel = shown(module { viewModelOf(::CounterViewModel) })
        viewModel.handleEvent(Unit)
        assertEquals(CounterViewModel::class, viewModel::class)
    }
}
