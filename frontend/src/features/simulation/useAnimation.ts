import { useCallback, useEffect, useState } from 'react'

export type Animation = {
  time: number
  playing: boolean
  toggle: () => void
  restart: () => void
  seek: (time: number) => void
}

// Moves a clock from 0 to totalSteps, at stepsPerSecond, and stops at the end. The clock is the number of
// simulation steps that have passed; it has fractions, so the picture can move smoothly between steps.
export function useAnimation(totalSteps: number, stepsPerSecond: number, autoPlay = true): Animation {
  const [time, setTime] = useState(0)
  const [wantsToPlay, setWantsToPlay] = useState(autoPlay)

  // Playing stops by itself at the end, without anything having to be switched off.
  const playing = wantsToPlay && time < totalSteps

  useEffect(() => {
    if (!playing) {
      return
    }
    let previous: number | null = null
    let frame = 0
    const tick = (now: number) => {
      if (previous !== null) {
        const elapsedSeconds = (now - previous) / 1000
        setTime((current) => Math.min(current + elapsedSeconds * stepsPerSecond, totalSteps))
      }
      previous = now
      frame = requestAnimationFrame(tick)
    }
    frame = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(frame)
  }, [playing, stepsPerSecond, totalSteps])

  const toggle = useCallback(() => {
    if (playing) {
      setWantsToPlay(false)
      return
    }
    // Pressing play at the end starts again from the beginning.
    setTime((current) => (current >= totalSteps ? 0 : current))
    setWantsToPlay(true)
  }, [playing, totalSteps])

  const restart = useCallback(() => {
    setTime(0)
    setWantsToPlay(true)
  }, [])

  // Moving the slider pauses the playback, so the picture stays where the user put it.
  const seek = useCallback(
    (target: number) => {
      setTime(Math.min(Math.max(target, 0), totalSteps))
      setWantsToPlay(false)
    },
    [totalSteps],
  )

  return { time, playing, toggle, restart, seek }
}
