import { useCallback, useState } from 'react'

/**
 * What a page keeps on its own history entry, beside the router's own fields: a tab, a place in a list.
 * Back, Forward and a reload find it there, as `rememberSaveable` keeps it on a back stack entry in Compose.
 */
const FIELD = 'mvi'

type Kept = Record<string, unknown>

/** React Router's key of the history entry shown, or null outside a router (a story, a test). */
export function currentEntry(): string | null {
  const key = (window.history.state as { key?: unknown } | null)?.key
  return typeof key === 'string' ? key : null
}

/** What [state], a history entry's state, keeps under [name], if it is there. */
export function readEntry(state: unknown, name: string): unknown {
  const kept = (state as Record<string, unknown> | null)?.[FIELD] as Kept | undefined
  return kept && typeof kept === 'object' ? kept[name] : undefined
}

/** [state] with [value] kept under [name], everything else in it as it was. */
export function withEntry(state: unknown, name: string, value: unknown): Record<string, unknown> {
  const base = state && typeof state === 'object' ? (state as Record<string, unknown>) : {}
  const kept = (base[FIELD] && typeof base[FIELD] === 'object' ? base[FIELD] : {}) as Kept
  return { ...base, [FIELD]: { ...kept, [name]: value } }
}

/**
 * State like `useState`, kept on the history entry shown when it changes: coming back to it, by Back or a reload, starts
 * from what was left. [name] is unique on its page; [valid] drops what an older version of the page left there.
 */
export function useEntryState<T>(name: string, initial: T, valid: (value: unknown) => value is T): [T, (value: T) => void] {
  const [value, setValue] = useState<T>(() => {
    const kept = readEntry(window.history.state, name)
    return valid(kept) ? kept : initial
  })
  const set = useCallback((next: T) => {
    setValue(next)
    window.history.replaceState(withEntry(window.history.state, name, next), '')
  }, [name])
  return [value, set]
}

/** A [valid] for `useEntryState` that takes one of [values]. */
export function oneOf<T extends string>(values: readonly T[]): (value: unknown) => value is T {
  return (value: unknown): value is T => typeof value === 'string' && (values as readonly string[]).includes(value)
}
