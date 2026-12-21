package com.anatero.kmp.mvi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.concurrent.Volatile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update

/**
 * A screen's ViewModel: one [State] the screen draws, and [Event]s the screen sends when the user acts.
 * Each screen has four files: `<Name>UiState`, `<Name>UiEvent`, `<Name>ViewModel` and `<Name>Screen`.
 *
 * The screen never asks for its data. [load] is a cold flow that runs while the screen collects [uiState]
 * with `collectAsStateWithLifecycle()`, so neither `init {}` nor a `LaunchedEffect` starts it.
 *
 * ```
 * data class CounterUiState(val count: Int? = null)
 * sealed interface CounterUiEvent { data object Add : CounterUiEvent }
 *
 * class CounterViewModel(private val api: CounterApi) : MVIViewModel<CounterUiState, CounterUiEvent>() {
 *     override fun initialState() = CounterUiState()
 *     override fun load() = api.watchCount().onEach { n -> update { copy(count = n) } }
 *     override fun handleEvent(event: CounterUiEvent) = when (event) {
 *         CounterUiEvent.Add -> update { copy(count = count?.plus(1)) }
 *     }
 * }
 * ```
 */
public abstract class MVIViewModel<State, Event> : ViewModel() {

    @Volatile
    private var observer: MviObserver? = null

    private val storeHolder = lazy { MutableStateFlow(initialState()).also { first -> observer?.onCreated(this, first.value) } }
    private val store by storeHolder

    private val reloads = MutableStateFlow(0)

    /** The state as it is now, for the ViewModel's own reads; the screen collects [uiState]. */
    protected val state: StateFlow<State> get() = store.asStateFlow()

    /**
     * What the screen draws. Collect it with `collectAsStateWithLifecycle()`: the first collector starts [load],
     * and it stops five seconds after the last one leaves, the time Android allows before an ANR.
     * Its value follows the state only while it is collected; read [state] inside the ViewModel.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    public val uiState: StateFlow<State> by lazy {
        merge(store, reloads.flatMapLatest { load().observed() }.withoutValues())
            .stateInWhileSubscribed(store.value)
    }

    /** Changes the state, for example `update { copy(loading = true) }`. */
    protected fun update(block: State.() -> State) {
        while (true) {
            val old = store.value
            val new = old.block()
            if (store.compareAndSet(old, new)) {
                if (old != new) observer?.onState(this, old, new)
                return
            }
        }
    }

    /** The state before anything has loaded. Called once. */
    public abstract fun initialState(): State

    /**
     * A cold flow that fills the state through [update]: a fetch, a watch, a database query, or several merged.
     * It runs while the screen is shown, is cancelled when it stops, and runs again when it comes back, so a fetch
     * should keep what the user typed. Catch failures with `catch`, which never mistakes cancellation for one.
     */
    protected open fun load(): Flow<*> = emptyFlow<Unit>()

    /** Runs [load] again from the start, for example after a change the screen made. */
    protected fun reload() {
        reloads.update { it + 1 }
    }

    /** Handles what the user did on the screen. */
    public abstract fun handleEvent(event: Event)

    /**
     * Reports what this ViewModel does to [observer] from now on. A dependency injection adapter such as
     * `mvi-koin` calls it when it hands the ViewModel to a screen; the ViewModel itself never knows. Only the first
     * observer is kept, so calling it on every composition is fine.
     */
    @MviDiApi
    public fun attachObserver(observer: MviObserver) {
        if (this.observer != null) return
        this.observer = observer
        if (storeHolder.isInitialized()) observer.onCreated(this, store.value)
        addCloseable(AutoCloseable { observer.onCleared(this) })
    }

    /** Shares this flow as a [StateFlow] while it is collected, and for five seconds after. */
    protected fun <T> Flow<T>.stateInWhileSubscribed(initialValue: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue)

    private fun Flow<*>.observed(): Flow<*> =
        onStart { observer?.onLoadStarted(this@MVIViewModel) }
            .onCompletion { cause -> observer?.onLoadStopped(this@MVIViewModel, cause) }

    private fun Flow<*>.withoutValues(): Flow<State> = transform { }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
