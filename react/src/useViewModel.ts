import { useCallback, useEffect, useLayoutEffect, useRef, useState, useSyncExternalStore } from 'react'
import { currentEntry } from './entryState.js'
import type { Handler, ViewModelClass, ViewModelOf } from './handler.js'
import { park, peekParked, takeParked, type Keep } from './parking.js'

/**
 * The `useViewModel` hook over the project's [viewModelOf], made once where the project wires its bridge:
 *
 * ```ts
 * import { viewModelOf } from '<app>-bridge'
 * export const useViewModel = createUseViewModel(viewModelOf)
 * ```
 */
export function createUseViewModel(viewModelOf: ViewModelOf) {
  /**
   * A screen's own ViewModel for as long as the component is on the page: its `UiState` as it is in Kotlin, and `send`
   * for its `UiEvent`s. [params] are its injected parameters, in their order; a change in [type] or [params] makes a new
   * one. Made in the effect, so StrictMode's mount, unmount, mount never uses a cleared one; the state is undefined until
   * it exists. With [keep] it is parked rather than cleared when the page leaves, and taken back when it returns, as a
   * back stack entry keeps its ViewModels in Compose.
   *
   * ```tsx
   * const [state, send] = useViewModel<NoteUiState, NoteUiEvent>(NoteViewModel, [noteId])
   * send(NoteUiEvent.Retry)
   * ```
   */
  return function useViewModel<S, E>(type: ViewModelClass, params: readonly unknown[] = [], keep?: Keep) {
    const [handler, setHandler] = useState<Handler<S, E> | undefined>(() =>
      keep ? (peekParked(keep, currentEntry()) as Handler<S, E> | undefined) : undefined,
    )
    // The entry this page was last drawn on: by the time it unmounts the address is already the next page's.
    const entry = useRef<string | null>(null)
    useLayoutEffect(() => {
      entry.current = currentEntry()
    })
    const keepId = keep ? `${keep.slot}/${keep.id}/${keep.frame === true}` : null
    useEffect(() => {
      const next = (keep && (takeParked(keep, currentEntry()) as Handler<S, E> | undefined)) ??
        (viewModelOf(type, [...params]) as Handler<S, E>)
      setHandler(next)
      return () => {
        if (keep) park(keep, entry.current, next)
        else next.dispose()
      }
      // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [type, ...params, keepId])
    const subscribe = useCallback((listener: () => void) => handler?.subscribe(listener) ?? (() => {}), [handler])
    const state = useSyncExternalStore(subscribe, () => handler?.getState())
    const send = useCallback((event: E) => handler?.dispatch(event), [handler])
    return [state as S | undefined, send] as const
  }
}
