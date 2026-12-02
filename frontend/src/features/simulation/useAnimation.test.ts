import { act, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useAnimation } from './useAnimation'

describe('useAnimation', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['requestAnimationFrame', 'cancelAnimationFrame', 'performance'] })
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  function advance(milliseconds: number) {
    act(() => {
      vi.advanceTimersByTime(milliseconds)
    })
  }

  it('startsPlayingFromZeroByDefault', () => {
    const { result } = renderHook(() => useAnimation(10, 4))

    expect(result.current.time).toBe(0)
    expect(result.current.playing).toBe(true)
  })

  it('canStartPaused', () => {
    const { result } = renderHook(() => useAnimation(10, 4, false))
    advance(1000)

    expect(result.current.playing).toBe(false)
    expect(result.current.time).toBe(0)
  })

  it('movesTheClockForwardAtTheChosenSpeed', () => {
    const { result } = renderHook(() => useAnimation(100, 4))

    advance(1000)

    expect(result.current.time).toBeGreaterThan(3.7)
    expect(result.current.time).toBeLessThan(4.2)
  })

  it('runsTwiceAsFastAtTwiceTheSpeed', () => {
    const slow = renderHook(() => useAnimation(100, 2))
    const fast = renderHook(() => useAnimation(100, 4))

    advance(1000)

    expect(fast.result.current.time).toBeGreaterThan(slow.result.current.time * 1.8)
  })

  it('stopsAtTheLastStep', () => {
    const { result } = renderHook(() => useAnimation(2, 4))

    advance(5000)

    expect(result.current.time).toBe(2)
    expect(result.current.playing).toBe(false)
  })

  it('pausesAndResumesWhereItStopped', () => {
    const { result } = renderHook(() => useAnimation(100, 4))
    advance(500)

    act(() => result.current.toggle())
    const pausedAt = result.current.time
    advance(1000)
    expect(result.current.playing).toBe(false)
    expect(result.current.time).toBe(pausedAt)

    act(() => result.current.toggle())
    advance(500)
    expect(result.current.playing).toBe(true)
    expect(result.current.time).toBeGreaterThan(pausedAt)
  })

  it('startsAgainFromTheBeginningWhenPlayIsPressedAtTheEnd', () => {
    const { result } = renderHook(() => useAnimation(2, 4))
    advance(5000)
    expect(result.current.playing).toBe(false)

    act(() => result.current.toggle())

    expect(result.current.playing).toBe(true)
    expect(result.current.time).toBe(0)
  })

  it('restartGoesBackToZeroAndPlays', () => {
    const { result } = renderHook(() => useAnimation(100, 4, false))
    act(() => result.current.seek(50))

    act(() => result.current.restart())

    expect(result.current.time).toBe(0)
    expect(result.current.playing).toBe(true)
  })

  it('pausesWhenTheUserMovesTheSlider', () => {
    const { result } = renderHook(() => useAnimation(100, 4))
    advance(300)

    act(() => result.current.seek(40))
    advance(1000)

    expect(result.current.playing).toBe(false)
    expect(result.current.time).toBe(40)
  })

  it('seekJumpsToAStepAndKeepsItWithinTheRange', () => {
    const { result } = renderHook(() => useAnimation(10, 4, false))

    act(() => result.current.seek(6.5))
    expect(result.current.time).toBe(6.5)

    act(() => result.current.seek(99))
    expect(result.current.time).toBe(10)

    act(() => result.current.seek(-4))
    expect(result.current.time).toBe(0)
  })
})
