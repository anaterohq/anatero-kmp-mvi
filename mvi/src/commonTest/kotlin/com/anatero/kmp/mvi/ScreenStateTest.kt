package com.anatero.kmp.mvi

import com.anatero.kmp.connectivity.OfflineException
import kotlin.test.Test
import kotlin.test.assertEquals

class ScreenStateTest {

    @Test
    fun loadingAgainKeepsContentAndShowsOfflineRetrying() {
        assertEquals(ScreenState.Loading, ScreenState.Loading.loadingAgain())
        assertEquals(ScreenState.Loading, ScreenState.Error(ErrorReason.Server).loadingAgain())
        assertEquals(ScreenState.Offline(retrying = true), ScreenState.Offline().loadingAgain())
        assertEquals(ScreenState.Content(1, refreshing = true), ScreenState.Content(1).loadingAgain())
    }

    @Test
    fun failedTellsOfflineFromErrorsByType() {
        assertEquals(ScreenState.Offline(), ScreenState.Loading.failed(OfflineException()))
        assertEquals(ScreenState.Error(ErrorReason.NotFound), ScreenState.Loading.failed(ReasonException(ErrorReason.NotFound)))
        assertEquals(ScreenState.Error(ErrorReason.Unknown), ScreenState.Loading.failed(IllegalStateException("Offline!")))
    }

    @Test
    fun aFailedRefreshKeepsTheContent() {
        assertEquals(
            ScreenState.Content(1, failure = ScreenState.Offline()),
            ScreenState.Content(1, refreshing = true).failed(OfflineException()),
        )
    }
}
