package com.anatero.kmp.mvi

/**
 * Told what an [MVIViewModel] does, for dev tools such as probe: its states, and when its `load()` runs. An app
 * that wants one gives it to its dependency injection in debug builds, and an adapter such as `mvi-koin` attaches
 * it to each ViewModel it creates; ViewModels and screens don't change. Without one, nothing is reported and
 * nothing is paid.
 *
 * Calls arrive on whichever thread changed the state, so an observer that keeps anything guards it. It doesn't
 * see the events a screen sends: `handleEvent` is called on the ViewModel directly.
 */
public interface MviObserver {
    /** [viewModel] has its first [state]: the first time its state is read or collected. */
    public fun onCreated(viewModel: MVIViewModel<*, *>, state: Any?) {}

    /** The state went from [old] to [new]. Not called when an update left it equal. */
    public fun onState(viewModel: MVIViewModel<*, *>, old: Any?, new: Any?) {}

    /** `load()` started: the screen began collecting `uiState`, or `reload()` was called. */
    public fun onLoadStarted(viewModel: MVIViewModel<*, *>) {}

    /**
     * `load()` stopped. [cause] is null when its flow completed, a `CancellationException` when the screen left
     * for five seconds or `reload()` replaced it, and anything else is a failure `load()` didn't catch.
     */
    public fun onLoadStopped(viewModel: MVIViewModel<*, *>, cause: Throwable?) {}

    /** [viewModel] is gone: its screen left the back stack. */
    public fun onCleared(viewModel: MVIViewModel<*, *>) {}
}
