// Kotlin's values as React reads them, without a copy per render: lists and maps as arrays and Maps, ScreenState in
// parts, Long as a number. Each keeps one view per Kotlin object, so React's comparisons and memos stay stable.

/** A Kotlin `List`, `Map` and `Set` as Kotlin/JS exports them, by shape. */
export interface KtList<T> { asJsReadonlyArrayView(): readonly T[] }
export interface KtMap<K, V> { asJsReadonlyMapView(): ReadonlyMap<K, V> }
export interface KtSet<T> { asJsReadonlySetView(): ReadonlySet<T> }

const lists = new WeakMap<object, readonly unknown[]>()
const maps = new WeakMap<object, ReadonlyMap<unknown, unknown>>()
const sets = new WeakMap<object, ReadonlySet<unknown>>()
const states = new WeakMap<object, object>()

/**
 * A Kotlin `List` as an array: the same array for the same list. Empty for null. A frozen copy, not Kotlin's
 * `asJsReadonlyArrayView()`, whose index past the end throws where an array gives `undefined`.
 */
export function list<T>(value: KtList<T> | null | undefined): readonly T[] {
  if (!value) return EMPTY as readonly T[]
  let array = lists.get(value)
  if (!array) lists.set(value, (array = Object.freeze([...value.asJsReadonlyArrayView()])))
  return array as readonly T[]
}

/** A Kotlin `Map` as a `Map`: the same one for the same map. Empty for null. */
export function map<K, V>(value: KtMap<K, V> | null | undefined): ReadonlyMap<K, V> {
  if (!value) return EMPTY_MAP as ReadonlyMap<K, V>
  let view = maps.get(value)
  if (!view) maps.set(value, (view = value.asJsReadonlyMapView()))
  return view as ReadonlyMap<K, V>
}

/** A Kotlin `Set` as a `Set`: the same one for the same set. Empty for null. */
export function set<T>(value: KtSet<T> | null | undefined): ReadonlySet<T> {
  if (!value) return EMPTY_SET as ReadonlySet<T>
  let view = sets.get(value)
  if (!view) sets.set(value, (view = value.asJsReadonlySetView()))
  return view as ReadonlySet<T>
}

/** A Kotlin `Long` (a bigint since ES2020) as a number, for counts, sizes and times well under 2^53. */
export function num(value: bigint): number
export function num(value: bigint | null | undefined): number | undefined
export function num(value: bigint | null | undefined): number | undefined {
  return value == null ? undefined : Number(value)
}

/** A screen part as React draws it (Compose's `ScreenStateContent`). [data] is the content, typed by the caller. */
export interface Loadable<T> {
  status: 'loading' | 'content' | 'error' | 'offline'
  data: T | undefined
  refreshing: boolean
  refreshFailed: boolean
  reason: string | null
  retrying: boolean
}


const EMPTY: readonly unknown[] = Object.freeze([])
const EMPTY_MAP: ReadonlyMap<unknown, unknown> = new Map()
const EMPTY_SET: ReadonlySet<unknown> = new Set()
const LOADING: Loadable<never> = Object.freeze({ status: 'loading', data: undefined, refreshing: false, refreshFailed: false, reason: null, retrying: false })

/** `com.anatero.kmp:mvi`'s exported `screenStateOf` and `screenStateFrom`, from the project's Kotlin/JS output. */
export interface ScreenStateFunctions {
  screenStateOf(state: unknown): object
  screenStateFrom(status: string, data: unknown, refreshing: boolean, refreshFailed: boolean, reason: string | null, retrying: boolean): unknown
}

/**
 * [loadable] and [screenState] over the project's Kotlin, made once where the project wires its bridge:
 *
 * ```ts
 * import { screenStateFrom, screenStateOf } from '<app>-bridge'
 * export const { loadable, screenState } = screenStates({ screenStateOf, screenStateFrom })
 * ```
 */
export function screenStates(kotlin: ScreenStateFunctions) {
  /** A Kotlin `ScreenState<T>` in parts: the same parts for the same state. Loading while there's none yet. */
  function loadable<T>(state: unknown): Loadable<T> {
    if (state == null || typeof state !== 'object') return LOADING as Loadable<T>
    let parts = states.get(state)
    if (!parts) states.set(state, (parts = kotlin.screenStateOf(state)))
    return parts as unknown as Loadable<T>
  }

  /**
   * A Kotlin `ScreenState` from a [Loadable], for stories that build a UiState by hand: [loadable] reads it back the
   * same. Only what a story sets is needed; the rest is loading's.
   */
  function screenState<T>(parts: Partial<Loadable<T>> & Pick<Loadable<T>, 'status'>): unknown {
    const p = { ...LOADING, ...parts }
    return kotlin.screenStateFrom(p.status, p.data ?? null, p.refreshing, p.refreshFailed, p.reason, p.retrying)
  }

  return { loadable, screenState }
}
