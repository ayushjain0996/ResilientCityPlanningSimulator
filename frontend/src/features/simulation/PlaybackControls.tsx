const SPEEDS = [1, 2, 4, 8]

type PlaybackControlsProps = {
  playing: boolean
  time: number
  totalSteps: number
  speed: number
  onToggle: () => void
  onRestart: () => void
  onSeek: (time: number) => void
  onSpeedChange: (speed: number) => void
}

function PlaybackControls({
  playing,
  time,
  totalSteps,
  speed,
  onToggle,
  onRestart,
  onSeek,
  onSpeedChange,
}: PlaybackControlsProps) {
  const step = Math.floor(time)
  return (
    <div role="group" aria-label="Playback controls">
      <button type="button" onClick={onToggle}>
        {playing ? 'Pause' : 'Play'}
      </button>{' '}
      <button type="button" onClick={onRestart}>
        Restart
      </button>{' '}
      <label htmlFor="simulation-position">Step</label>{' '}
      <input
        id="simulation-position"
        type="range"
        min={0}
        max={totalSteps}
        step="any"
        value={time}
        aria-valuetext={`Step ${step} of ${totalSteps}`}
        onChange={(event) => onSeek(Number(event.target.value))}
      />{' '}
      <span>
        {step} / {totalSteps}
      </span>{' '}
      <label htmlFor="simulation-speed">Speed</label>{' '}
      <select
        id="simulation-speed"
        value={speed}
        onChange={(event) => onSpeedChange(Number(event.target.value))}
      >
        {SPEEDS.map((option) => (
          <option key={option} value={option}>
            {option} steps per second
          </option>
        ))}
      </select>
    </div>
  )
}

export default PlaybackControls
