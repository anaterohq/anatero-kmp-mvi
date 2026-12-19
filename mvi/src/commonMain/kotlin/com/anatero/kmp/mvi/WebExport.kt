package com.anatero.kmp.mvi

/**
 * Exports a ViewModel, its `UiState`, its `UiEvent` and the models they hold to TypeScript, so a React app draws the
 * same state Compose draws. `JsExport` on Kotlin/JS, nothing on the other targets, where common code can't name
 * `JsExport` at all.
 */
@OptIn(ExperimentalMultiplatform::class)
@OptionalExpectation
@Target(AnnotationTarget.CLASS, AnnotationTarget.PROPERTY, AnnotationTarget.FUNCTION, AnnotationTarget.FILE)
public expect annotation class WebExport()
