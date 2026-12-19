/** What a page holds from Kotlin and must let go of: a ViewModel's handler, or a controller. */
export interface Disposable {
  dispose(): void
}

/**
 * A ViewModel that outlives its page, as Compose keeps one past its screen: one per [slot], made again when [id]
 * changes. [frame] keeps it for the whole frame around the pages; otherwise it comes back only to the
 * history entry it was left on (Back from a page opened over it), as a back stack entry keeps its ViewModels, and only
 * for [ENTRY_KEEP_MS], since nothing says when the browser drops that entry.
 */
export interface Keep {
  slot: string
  id: string
  frame?: boolean
}

/** How long a page left for another keeps its ViewModel for Back to find: a short leave, not the whole history. */
export const ENTRY_KEEP_MS = 5 * 60_000

interface Parked {
  id: string
  entry: string | null
  frame: boolean
  held: Disposable
  timer?: ReturnType<typeof setTimeout>
}

const parked = new Map<string, Parked>()

function matches(it: Parked, keep: Keep, entry: string | null): boolean {
  return it.id === keep.id && (it.frame || it.entry === entry)
}

/** The [keep] one left on this entry or for the frame, still parked: the first render draws it, not a skeleton. */
export function peekParked(keep: Keep, entry: string | null): Disposable | undefined {
  const it = parked.get(keep.slot)
  return it && matches(it, keep, entry) ? it.held : undefined
}

/** The [keep] one left on this entry or for the frame, taken out of the parking; any other in its slot is disposed. */
export function takeParked(keep: Keep, entry: string | null): Disposable | undefined {
  const it = parked.get(keep.slot)
  if (!it) return undefined
  parked.delete(keep.slot)
  clearTimeout(it.timer)
  if (matches(it, keep, entry)) return it.held
  it.held.dispose()
  return undefined
}

function drop(slot: string) {
  const it = parked.get(slot)
  if (!it) return
  parked.delete(slot)
  clearTimeout(it.timer)
  it.held.dispose()
}

/** Leaves [held] in its slot for its page to come back to, in place of the one that was there. */
export function park(keep: Keep, entry: string | null, held: Disposable) {
  drop(keep.slot)
  const it: Parked = { id: keep.id, entry, frame: keep.frame === true, held }
  if (!it.frame) {
    it.timer = setTimeout(() => {
      if (parked.get(keep.slot) !== it) return
      parked.delete(keep.slot)
      held.dispose()
    }, ENTRY_KEEP_MS)
  }
  parked.set(keep.slot, it)
}

/** Everything parked disposed: what one person kept in one team is never another's. */
export function disposeParked() {
  for (const slot of [...parked.keys()]) drop(slot)
}
