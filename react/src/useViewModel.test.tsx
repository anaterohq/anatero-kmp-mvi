import { act, render } from '@testing-library/react'
import { StrictMode } from 'react'
import { describe, expect, it } from 'vitest'
import type { Handler, ViewModelClass } from './handler.js'
import { createUseViewModel } from './useViewModel.js'

class FakeViewModel {}

function fakeKotlin() {
  const made: { disposed: boolean; set(n: number): void }[] = []
  const viewModelOf = (_type: ViewModelClass, params: unknown[]): Handler<unknown, unknown> => {
    let state = { n: params[0] as number }
    const listeners = new Set<() => void>()
    const it = {
      disposed: false,
      set(n: number) { state = { n }; listeners.forEach((l) => l()) },
      getState: () => state,
      subscribe(l: () => void) { listeners.add(l); return () => listeners.delete(l) },
      dispatch() {},
      dispose() { it.disposed = true },
    }
    made.push(it)
    return it
  }
  return { made, useViewModel: createUseViewModel(viewModelOf) }
}

describe('useViewModel', () => {
  it('draws the state, follows its changes, and disposes on unmount, StrictMode included', () => {
    const { made, useViewModel } = fakeKotlin()
    function Screen() {
      const [state] = useViewModel<{ n: number }, never>(FakeViewModel, [1])
      return <p>{state ? state.n : 'loading'}</p>
    }
    const { container, unmount } = render(<StrictMode><Screen /></StrictMode>)
    const live = made[made.length - 1]
    expect(container.textContent).toBe('1')
    act(() => live.set(2))
    expect(container.textContent).toBe('2')
    unmount()
    expect(made.every((it) => it.disposed)).toBe(true)
  })
})
