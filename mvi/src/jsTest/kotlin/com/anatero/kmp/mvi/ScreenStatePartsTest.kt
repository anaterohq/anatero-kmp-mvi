package com.anatero.kmp.mvi

import kotlin.test.Test
import kotlin.test.assertEquals

class ScreenStatePartsTest {
    private fun roundTrip(state: ScreenState<*>): Any {
        val parts = screenStateOf(state)
        return screenStateFrom(parts.status, parts.data, parts.refreshing, parts.refreshFailed, parts.reason, parts.retrying)
    }

    @Test
    fun everyStateComesBackFromItsParts() {
        listOf(
            ScreenState.Loading,
            ScreenState.Content("x"),
            ScreenState.Content("x", refreshing = true),
            ScreenState.Content("x", failure = ScreenState.Error(ErrorReason.Server)),
            ScreenState.Content("x", failure = ScreenState.Offline()),
            ScreenState.Error(ErrorReason.NotFound),
            ScreenState.Offline(),
            ScreenState.Offline(retrying = true),
        ).forEach { assertEquals(it, roundTrip(it)) }
    }

    @Test
    fun partsNameTheStatus() {
        assertEquals("loading", screenStateOf(ScreenState.Loading).status)
        assertEquals("content", screenStateOf(ScreenState.Content(1)).status)
        assertEquals("error", screenStateOf(ScreenState.Error(ErrorReason.NotAllowed)).status)
        assertEquals("NotAllowed", screenStateOf(ScreenState.Error(ErrorReason.NotAllowed)).reason)
        assertEquals("offline", screenStateOf(ScreenState.Offline()).status)
        assertEquals("loading", screenStateOf("not a state").status)
    }
}
