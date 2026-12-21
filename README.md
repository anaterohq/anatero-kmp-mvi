# anatero-kmp-mvi

[![Maven Central](https://img.shields.io/maven-central/v/com.anatero.kmp/mvi?label=Maven%20Central)](https://central.sonatype.com/artifact/com.anatero.kmp/mvi)
[![CI](https://github.com/anaterohq/anatero-kmp-mvi/actions/workflows/ci.yml/badge.svg)](https://github.com/anaterohq/anatero-kmp-mvi/actions/workflows/ci.yml)
[![Kotlin](https://img.shields.io/badge/dynamic/toml?url=https://raw.githubusercontent.com/anaterohq/anatero-gradle-plugins/main/gradle/libs.versions.toml&query=%24.versions.kotlin&label=Kotlin&logo=kotlin&color=7F52FF)](https://kotlinlang.org)
[![Platforms](https://img.shields.io/badge/platforms-android%2024%2B%20%7C%20iOS%20%7C%20JVM%20%7C%20wasm%20%7C%20js-lightgrey)](#install)
[![API reference](https://javadoc.io/badge2/com.anatero.kmp/mvi/API%20reference.svg)](https://javadoc.io/doc/com.anatero.kmp/mvi)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue)](LICENSE)

`MVIViewModel`, the base of every screen's ViewModel, and `ScreenState`, the four states of a screen that loads data, on Android, iOS, desktop and web, with the Compose views that draw those states.

| Artifact | Package | What it holds |
|---|---|---|
| `com.anatero.kmp:mvi` | `com.anatero.kmp.mvi` | `MVIViewModel`, `ScreenState`, `MviObserver` and the React bridge's pieces. No DI dependency and no Compose, so it fits any app. |
| `com.anatero.kmp:mvi-koin` | `com.anatero.kmp.mvi.koin` | Optional, for apps on Koin: `koinMviViewModel()`, which hands a screen its ViewModel with Koin's observer attached. |
| `com.anatero.cmp:mvi-states` | `com.anatero.cmp.mvi` | Optional, for Compose screens: draws a `ScreenState`, loading, content, error and offline, with Retry, in ten languages. See [Draw the states](#draw-the-states). |

`mvi-koin` is an adapter, not a requirement: an app wires its ViewModels however it likes. Another framework (Metro, Kodein, Hilt) can get an adapter of its own, `mvi-<framework>`, doing the same with `attachObserver`.

## Why it exists

A screen needs one state it draws and one way to receive what the user did. Without a shared base, each project, and each agent, writes its own variant. `MVIViewModel` is that base in about 40 lines.

Don't use it for logic that isn't a screen. That belongs in a use case or a repository.

## Install

```kotlin
kotlin.sourceSets.commonMain.dependencies {
    implementation("com.anatero.kmp:mvi:1.0.0")
    // or, once the Anatero catalog lists 1.0.0: implementation(anatero.mvi)

    // optional, only for apps on Koin:
    implementation("com.anatero.kmp:mvi-koin:1.0.0") // or anatero.mvi.koin, once the catalog lists 1.0.0

    // optional, to draw ScreenState in Compose:
    implementation("com.anatero.cmp:mvi-states:1.0.0") // or anatero.mvi.states, once the catalog lists 1.0.0
}
```

Targets: `android · iosArm64 · iosSimulatorArm64 · jvm · wasmJs · js`. `mvi-states` has no `js`: it is Compose, and a React app draws its own states.

## Use

```kotlin
data class CounterUiState(val count: Int = 0)

sealed interface CounterUiEvent {
    data object Add : CounterUiEvent
}

class CounterViewModel : MVIViewModel<CounterUiState, CounterUiEvent>() {
    override fun initialState() = CounterUiState()

    override fun handleEvent(event: CounterUiEvent) = when (event) {
        CounterUiEvent.Add -> update { copy(count = count + 1) }
    }
}
```

The screen takes its ViewModel as a parameter, collects `viewModel.uiState` with `collectAsStateWithLifecycle()` and calls `viewModel.handleEvent(...)`. Where the ViewModel comes from is the app's choice: `viewModel { CounterViewModel() }`, any DI framework, or `koinMviViewModel()` from `mvi-koin`.

## Load data

Give the ViewModel its data through `load()`, a cold flow that writes the state with `update`. Don't fetch from `init {}` or from a `LaunchedEffect`.

```kotlin
class TaskViewModel(private val api: TaskApi, private val taskId: String) : MVIViewModel<TaskUiState, TaskUiEvent>() {
    override fun initialState() = TaskUiState()

    override fun load() = api.watchTask(taskId)
        .onEach { task -> update { copy(task = task, error = null) } }
        .catch { e -> update { copy(error = e.message) } }

    override fun handleEvent(event: TaskUiEvent) {
        when (event) {
            TaskUiEvent.Rename -> viewModelScope.launch { api.rename(taskId, state.value.title); reload() }
        }
    }
}
```

- **When it runs:** from the moment the screen starts collecting `uiState` with `collectAsStateWithLifecycle()` until five seconds after it stops. Leaving the screen or sending the app to the background stops it. Coming back within five seconds keeps the same run, and coming back later starts it again.
- **`reload()`** runs `load()` again from the start, for example after a change the screen made.
- **`state`** is the state as it is now, for the ViewModel's own reads. `uiState` follows it only while the screen collects, so read `state.value` inside the ViewModel, never `uiState.value`.
- **Failures:** use the flow's `catch`. It never mistakes the cancellation that stops `load()` for an error. `runCatching` does, and would show one each time the screen goes away.
- **Several sources:** `merge(...)` them. For data that follows the state, such as a filter or the open item, use `state.map { it.filter }.distinctUntilChanged().flatMapLatest { ... }`, so a newer filter cancels the older request.
- **Typed input:** a fetch that runs again must not overwrite what the user typed. Fill a form only when it is still empty, as in `copy(form = form ?: loaded.toForm())`.
- **Tests:** collect `uiState` in the test, or nothing loads. See `MVIViewModelTest`.

### Why

Where to start loading a screen's data is a common debate on Android, and both usual answers have a cost:

- **`ViewModel.init {}`** has a side effect at creation. The work starts before anyone shows the screen, it can't be started again, and tests must arrange everything before building the ViewModel.
- **`LaunchedEffect` in the screen** makes the UI decide when data loads. It runs again each time the screen comes back into composition, which a ViewModel outliving its composable doesn't expect.

Ian Lake, from Google's Android Toolkit team, calls both anti-patterns. What he recommends instead is the lazy observation `MVIViewModel` builds in: a cold flow shared as a `StateFlow` with `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`, collected with `collectAsStateWithLifecycle()`. The flow starts with the first collector and stops after the last one. Five seconds is the ANR deadline, so a configuration change or a quick return doesn't restart it, while the background does stop it. Live watches, socket streams and polling stop when nobody looks, instead of running for as long as the ViewModel lives.

Sources:

- Jaewoong Eum (skydoves), [Loading Initial Data in LaunchedEffect vs. ViewModel](https://proandroiddev.com/loading-initial-data-in-launchedeffect-vs-viewmodel-f1747c20ce62), ProAndroidDev, August 2024. It compares both options, quotes Ian Lake, and explains the 5,000 ms.
- [Pokedex-Compose](https://github.com/skydoves/pokedex-compose)'s `HomeViewModel`, the article's example: `stateIn` with `WhileSubscribed(5_000)`, and a page index with `flatMapLatest` to fetch again. `reload()` is that index.
- Manuel Vivo, Android Developers, [Consuming flows safely in Jetpack Compose](https://medium.com/androiddevelopers/consuming-flows-safely-in-jetpack-compose-cde014d0d5a3), for `collectAsStateWithLifecycle()`.

The article shows one `StateFlow` per piece of data. `MVIViewModel` keeps one state per screen, which events change too, so `load()` writes it with `update` and `uiState` merges the two. That way it starts and stops the way the article says, and still writes like any other MVI change.

### Cold and hot flows

Cold or hot is about who starts the work, not whether data keeps coming.

- **Cold:** nothing runs until something collects, and each collector gets its own run. `flow { }`, a gRPC or WebSocket watch, Room's `Flow<List<T>>` and SQLDelight's `asFlow()` are cold, even though they keep emitting for as long as you collect. `load()` is cold.
- **Hot:** it runs and holds values with no collector, and collectors share one run. `StateFlow` and `SharedFlow` are hot. `uiState` is hot.
- **`stateIn`** turns a cold flow into a hot `StateFlow`. Its `SharingStarted` decides when the cold flow behind it runs: `Eagerly` from the start, `Lazily` from the first collector on, `WhileSubscribed(5_000)` while collected plus five seconds.

From a database, `load()` is the query: `dao.observeTasks().onEach { list -> update { copy(tasks = list) } }`. The query and its change listener run only while the screen shows. When it comes back, the query runs again, a local read that costs almost nothing. Add `distinctUntilChanged()` if the query emits again on unrelated writes to its table.

From a repository's hot `StateFlow`, `load()` only stops the screen's subscription. The producer keeps running under the repository's own `SharingStarted`, and a `StateFlow` gives its current value as soon as the screen comes back. A `SharedFlow` with no replay drops what it sends while the screen isn't collecting, which is right for one-time events and wrong for data.

## Screen states

A screen that loads data is loading, showing content, failed, or offline. `ScreenState<T>` names all four, so the screen draws them with one exhaustive `when` instead of guessing from nullable fields:

```kotlin
data class ProjectUiState(val project: ScreenState<Project> = ScreenState.Loading)

override fun load() = api.watchProject(id)
    .onStart { update { copy(project = project.loadingAgain()) } }
    .onEach { p -> update { copy(project = ScreenState.Content(p)) } }
    .retryWhenOnline(connectivity) { e -> update { copy(project = project.failed(e)) } }
    .catch { e -> update { copy(project = project.failed(e)) } }
```

- `Content(data, refreshing, failure)`: a reload that fails keeps the data on screen and sets `failure`, for a banner.
- `Error(reason)` and `Offline(retrying)` are the two `Failure`s. `failed(e)` picks one: `Offline` for `OfflineException` (from `com.anatero.kmp:connectivity`, which this library depends on), `Error(reason)` for a `ReasonException`, `Error(Unknown)` for anything else. Never show an exception's message.
- `retryWhenOnline` (connectivity) reloads by itself once the network is back. `com.anatero.cmp:mvi-states` draws the four states.

### Draw the states

Each screen that loads data needs the same three views besides its content, worded the same way and translated. Without a shared set, each screen, and each agent, writes its own. `com.anatero.cmp:mvi-states` has them once, themed by `MaterialTheme`, so a project's design system restyles them. Strings: English, Arabic, German, Spanish, French, Hebrew, Hindi, Japanese, Portuguese and Chinese.

```kotlin
ScreenStateContent(state.project, onRetry = { onEvent(ProjectUiEvent.Retry) }, onLeave = onBack) { project ->
    ProjectContent(project)
}
```

- Loading fills the content's space with `LocalLoadingIndicator`, a progress indicator after 300 ms by default. Provide your own loader once, at the app's root, to use it everywhere.
- Error says what went wrong, with Retry, and "Go back" when retrying won't help and you pass `onLeave`.
- Offline says the device is offline and that the screen reloads by itself, with a Retry button that shows progress.
- Content that failed to reload stays, under a `RefreshFailedBanner`.

Use `LoadingState`, `ErrorState`, `OfflineState` and `FailureState` directly when a screen draws its own `when`. Don't use them for screens that don't load data.

Every state names its parts with [`com.anatero.cmp:automation-context`](https://github.com/anaterohq/anatero-cmp-automation-context), so tests and probe find them in every language:

| State | Context | Parts |
|---|---|---|
| `LoadingState` | `loading_state` | `indicator` |
| `ErrorState` | `error_state` | `title_text`, `message_text`, `retry_button`, `leave_button` |
| `OfflineState` | `offline_state` | `title_text`, `message_text`, `retry_button` |
| `RefreshFailedBanner` | `refresh_failed_banner` | `message_text`, `retry_button` |

Inside a screen's own context the ids join it: Retry on a failed Home is `home_screen_error_state_retry_button` (`probe tap --id home_screen_error_state_retry_button`). Pass `id` to tell two states on one screen apart.

## React on the web

A React app draws the same ViewModels through a Kotlin/JS bridge module, with nothing mapped by hand:

- `@WebExport` on each ViewModel, `UiState`, `UiEvent` and model React reads: `JsExport` on Kotlin/JS, nothing elsewhere.
- `ViewModelHandler` holds one ViewModel in a store of its own: `getState()` returns the same object until the state changes, `subscribe` collects `uiState` (which runs `load()`) only while someone listens, `dispatch` sends an event, `dispose` clears it. Make one with `viewModelHandler { ... }`, around a ViewModel made however the app makes them. An app on Koin, for example, exports its own `viewModelOf(type, params)` from its bridge:

```kotlin
@JsExport
fun <S, E> viewModelOf(type: JsClass<*>, params: Array<Any?>): ViewModelHandler<S, E> = viewModelHandler {
    KoinPlatform.getKoin().get<ViewModel>(type.kotlin as KClass<ViewModel>, null) { parametersOf(*params) } as MVIViewModel<S, E>
}
```

- `screenStateOf` reads a `ScreenState` in parts; `screenStateFrom` builds one, for stories.
- `Snapshots` is the same collect-while-subscribed snapshot for any other `StateFlow` the bridge hands React.

The React half is the npm package `@anatero/mvi-react` in [`react/`](react), at the same version as mvi (`npm install @anatero/mvi-react`): `createUseViewModel(viewModelOf)`, pages kept for Back (`Keep`, `disposeParked`), state kept on the history entry (`useEntryState`), and Kotlin values read without a copy per render (`list`, `map`, `set`, `num`, and `screenStates({ screenStateOf, screenStateFrom })` for `loadable`).

## Dev tools

An `MVIViewModel` can report to an `MviObserver`, for dev tools such as probe: its first state, each change with the old and new state, `load()` starting and stopping (completed, cancelled, or failed), and the ViewModel leaving. ViewModels and screens never see it: whatever hands a ViewModel to a screen attaches it, with `attachObserver` (opt in to `MviDiApi`). That is the job of a DI adapter. With Koin, add the optional `com.anatero.kmp:mvi-koin`, get ViewModels with `koinMviViewModel()`, and give Koin an observer in debug builds only:

```kotlin
if (debug) single<MviObserver> {
    object : MviObserver {
        override fun onState(viewModel: MVIViewModel<*, *>, old: Any?, new: Any?) = logger.d("Mvi") { "${viewModel::class.simpleName}: $new" }
    }
}
```

Without an observer, nothing is reported and each report is one null check. Events aren't reported, because the screen calls `handleEvent` on the ViewModel directly. Calls arrive on the thread that changed the state.

## Contribute

```bash
./gradlew check
```

See [CONTRIBUTING.md](CONTRIBUTING.md).
