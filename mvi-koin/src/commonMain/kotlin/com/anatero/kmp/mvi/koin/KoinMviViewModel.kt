package com.anatero.kmp.mvi.koin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.anatero.kmp.mvi.MVIViewModel
import com.anatero.kmp.mvi.MviDiApi
import com.anatero.kmp.mvi.MviObserver
import org.koin.compose.currentKoinScope
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.ParametersDefinition
import org.koin.core.qualifier.Qualifier
import org.koin.core.scope.Scope

/**
 * The [MVIViewModel] a screen draws, from Koin, like `koinViewModel()`. When Koin has an [MviObserver], in a
 * debug build for example, the ViewModel reports to it; without one, nothing is reported. Koin is asked once per
 * ViewModel, not on every recomposition.
 *
 * ```
 * @Composable
 * fun NotesScreen(viewModel: NotesViewModel = koinMviViewModel()) { ... }
 * ```
 */
@OptIn(MviDiApi::class)
@Composable
public inline fun <reified VM : MVIViewModel<*, *>> koinMviViewModel(
    qualifier: Qualifier? = null,
    viewModelStoreOwner: ViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
        "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
    },
    key: String? = null,
    scope: Scope = currentKoinScope(),
    noinline parameters: ParametersDefinition? = null,
): VM {
    val viewModel = koinViewModel<VM>(qualifier, viewModelStoreOwner, key, scope = scope, parameters = parameters)
    remember(viewModel, scope) { scope.getOrNull<MviObserver>()?.let(viewModel::attachObserver) }
    return viewModel
}
