@file:OptIn(ExperimentalJsExport::class)

package com.anatero.kmp.mvi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlin.reflect.KClass

/**
 * One screen's ViewModel as React holds it: its own `UiState` and `UiEvent`, exported with [WebExport], with nothing
 * mapped in between. The ViewModel lives in a store of its own, as a back stack entry's does in Compose, and [dispose]
 * clears it when React unmounts. Made with [viewModelHandler].
 */
@JsExport
public class ViewModelHandler<S, E> internal constructor(private val viewModel: MVIViewModel<S, E>, private val store: ViewModelStore) {
    private val scope = MainScope()
    private val snapshots = Snapshots(scope, viewModel.uiState) { it }

    /** The state now: the same object until it changes, as React's `useSyncExternalStore` needs. */
    public fun getState(): S = snapshots.current()

    /** Calls [listener] on each change; collecting runs the ViewModel's `load()`, as Compose's collecting does. */
    public fun subscribe(listener: () -> Unit): () -> Unit = snapshots.subscribe(listener)

    /** Sends what the person did, as a Compose screen's `onEvent` does. */
    public fun dispatch(event: E): Unit = viewModel.handleEvent(event)

    /** Stops collecting and clears the ViewModel. */
    public fun dispose() {
        scope.cancel()
        store.clear()
    }
}

/**
 * A handler over the ViewModel [create] makes, in a store of its own. A project with dependency injection exports its
 * own `viewModelOf(type, params)` that calls this with its container's factory, so React names the ViewModel class.
 */
public fun <S, E> viewModelHandler(create: () -> MVIViewModel<S, E>): ViewModelHandler<S, E> {
    val store = ViewModelStore()
    val factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T = create() as T
    }
    @Suppress("UNCHECKED_CAST")
    val viewModel = ViewModelProvider.create(store, factory)[MVIViewModel::class] as MVIViewModel<S, E>
    return ViewModelHandler(viewModel, store)
}
