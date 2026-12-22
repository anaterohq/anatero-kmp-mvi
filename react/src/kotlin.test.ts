import { describe, expect, it } from 'vitest'
import { list, num, screenStates } from './kotlin.js'

const kt = <T>(items: T[]) => ({ asJsReadonlyArrayView: () => items as readonly T[] })

describe('list', () => {
  it('gives the same frozen array for the same list, and an empty one for null', () => {
    const value = kt([1, 2])
    expect(list(value)).toBe(list(value))
    expect(Object.isFrozen(list(value))).toBe(true)
    expect(list(value)[5]).toBeUndefined()
    expect(list(null)).toEqual([])
  })
})

describe('num', () => {
  it('reads a Long as a number', () => {
    expect(num(42n)).toBe(42)
    expect(num(undefined)).toBeUndefined()
  })
})

describe('screenStates', () => {
  const parts = { status: 'content', data: 'x', refreshing: false, refreshFailed: false, reason: null, retrying: false }
  let calls = 0
  const { loadable, screenState } = screenStates({
    screenStateOf: () => { calls++; return parts },
    screenStateFrom: (status, data) => ({ status, data }),
  })

  it('reads each state once, and loading while there is none', () => {
    const state = {}
    expect(loadable(state)).toBe(loadable(state))
    expect(calls).toBe(1)
    expect(loadable(undefined).status).toBe('loading')
  })

  it('builds a state with loading defaults for what a story leaves out', () => {
    expect(screenState({ status: 'offline' })).toEqual({ status: 'offline', data: null })
  })
})
