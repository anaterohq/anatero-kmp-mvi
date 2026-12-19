/**
 * What `com.anatero.kmp:mvi`'s `ViewModelHandler` is to TypeScript. Written here by shape, since its declaration is
 * generated into each project's own Kotlin/JS output, not this package.
 */
export interface Handler<S, E> {
  getState(): S
  subscribe(listener: () => void): () => void
  dispatch(event: E): void
  dispose(): void
}

/** An exported ViewModel class, such as `NoteViewModel`: React passes the class, the project's container makes it. */
export type ViewModelClass = abstract new (...args: never[]) => unknown

/** The project's exported `viewModelOf(type, params)`, which makes the ViewModel and wraps it with `viewModelHandler`. */
export type ViewModelOf = (type: ViewModelClass, params: unknown[]) => Handler<unknown, unknown>
