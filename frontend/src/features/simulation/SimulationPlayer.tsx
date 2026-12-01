import { useState } from 'react'
import type { RoadResponse, SimulationResponse } from '../../api/simulation'
import PlaybackControls from './PlaybackControls'
import SimulationCanvas from './SimulationCanvas'
import { useAnimation } from './useAnimation'

const DEFAULT_SPEED = 4

type SimulationPlayerProps = {
  roads: RoadResponse[]
  result: SimulationResponse
}

// Plays a finished simulation on the map. It starts playing as soon as it appears, and the user can pause it,
// jump to any step, change the speed or watch it again.
function SimulationPlayer({ roads, result }: SimulationPlayerProps) {
  const [speed, setSpeed] = useState(DEFAULT_SPEED)
  const animation = useAnimation(result.steps, speed)

  return (
    <div>
      <p>
        Seed {result.seed} · {result.steps} steps · {result.vehicleCount} vehicles. Each dot is a vehicle, and the
        line behind it is where it has just been.
      </p>
      <SimulationCanvas roads={roads} vehicles={result.vehicles} time={animation.time} />
      <PlaybackControls
        playing={animation.playing}
        time={animation.time}
        totalSteps={result.steps}
        speed={speed}
        onToggle={animation.toggle}
        onRestart={animation.restart}
        onSeek={animation.seek}
        onSpeedChange={setSpeed}
      />
    </div>
  )
}

export default SimulationPlayer
