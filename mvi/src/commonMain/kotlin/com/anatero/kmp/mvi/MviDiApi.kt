package com.anatero.kmp.mvi

/** For dependency injection adapters such as `mvi-koin`, which attach an [MviObserver]. Apps never call it. */
@RequiresOptIn(message = "For dependency injection adapters such as mvi-koin. Apps never call it.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION)
public annotation class MviDiApi
