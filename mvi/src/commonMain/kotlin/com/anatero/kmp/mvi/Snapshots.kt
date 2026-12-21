package com.anatero.kmp.mvi

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * A [StateFlow] as a UI outside Compose reads it, such as React's `useSyncExternalStore`: [states] is collected only
 * while someone subscribes, as `collectAsStateWithLifecycle()` collects it (which is what runs a ViewModel's `load()`),
 * and [current] returns the same snapshot until the state changes, since React compares snapshots with `Object.is`.
 * [view] turns a state into its snapshot, once per change.
 */
public class Snapshots<S, V>(private val scope: CoroutineScope, private val states: StateFlow<S>, private val view: (S) -> V) {
    private var last = states.value
    private var snapshot = view(last)
    private val listeners = mutableSetOf<() -> Unit>()
    private var collecting: Job? = null

    /** The snapshot of the state now: the same object until the state changes. */
    public fun current(): V = snapshot

    /** Calls [listener] after each change, and returns what stops it. The first subscriber starts collecting, undispatched so
     * a change made before the collector starts isn't missed; the last one's stop ends it. */
    public fun subscribe(listener: () -> Unit): () -> Unit {
        listeners += listener
        collecting = collecting ?: scope.launch(start = CoroutineStart.UNDISPATCHED) {
            states.collect { s ->
                if (s != last) {
                    last = s
                    snapshot = view(s)
                    listeners.toList().forEach { it() }
                }
            }
        }
        return {
            listeners -= listener
            if (listeners.isEmpty()) {
                collecting?.cancel()
                collecting = null
            }
        }
    }
}
