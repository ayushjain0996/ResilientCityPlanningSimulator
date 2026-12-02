import { useEffect, useState, type FormEvent } from 'react'
import { ApiError } from '../../api/client'
import {
  getRoadNetwork,
  runSimulation,
  type RoadResponse,
  type SimulationResponse,
} from '../../api/simulation'
import type { Role } from '../../auth/auth'
import SimulationCanvas from './SimulationCanvas'
import SimulationPlayer from './SimulationPlayer'

// The same limits as the backend and the engine. They are checked again there; these only save a round trip.
const MAX_SEED = Number.MAX_SAFE_INTEGER
const MAX_STEPS = 200
const MAX_VEHICLES = 100

type SimulationPanelProps = {
  role: Role | null
}

type MapState =
  | { kind: 'loading' }
  | { kind: 'ready'; roads: RoadResponse[] }
  | { kind: 'failed'; message: string }

type RunState =
  | { kind: 'idle' }
  | { kind: 'running' }
  | { kind: 'done'; result: SimulationResponse; runNumber: number }
  | { kind: 'failed'; message: string }

function wholeNumber(text: string, min: number, max: number): number | null {
  const value = Number(text.trim())
  return text.trim() !== '' && Number.isInteger(value) && value >= min && value <= max ? value : null
}

function mapFailureMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return 'The backend did not accept your session. Sign out and sign in again.'
    }
    if (error.status === 403) {
      return 'Your account has no role yet, so the map is not available.'
    }
    if (error.status === 502) {
      return 'The map is not available. Check that the simulation engine is running and has a map.'
    }
    return `The map could not be loaded (status ${error.status}).`
  }
  return 'The backend could not be reached.'
}

function failureMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return 'The backend did not accept your session. Sign out and sign in again.'
    }
    if (error.status === 403) {
      return 'Only a planner can run a simulation.'
    }
    if (error.status === 502) {
      return 'The simulation engine could not run the simulation. Check that it is running and try again.'
    }
    return `The backend could not run the simulation (status ${error.status}).`
  }
  return 'The backend could not be reached.'
}

// Shows the city's map and, when a planner runs a simulation, plays it: vehicles driving around on the real roads.
// The map and the result come from the Simulation Engine; the UI only ever talks to the backend.
function SimulationPanel({ role }: SimulationPanelProps) {
  const [seedText, setSeedText] = useState('15')
  const [stepsText, setStepsText] = useState('60')
  const [vehiclesText, setVehiclesText] = useState('30')
  const [map, setMap] = useState<MapState>({ kind: 'loading' })
  const [run, setRun] = useState<RunState>({ kind: 'idle' })
  const [runCount, setRunCount] = useState(0)

  useEffect(() => {
    let cancelled = false
    getRoadNetwork()
      .then((network) => {
        if (!cancelled) {
          setMap({ kind: 'ready', roads: network.roads })
        }
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setMap({ kind: 'failed', message: mapFailureMessage(error) })
        }
      })
    return () => {
      cancelled = true
    }
  }, [])

  const seed = wholeNumber(seedText, 0, MAX_SEED)
  const steps = wholeNumber(stepsText, 1, MAX_STEPS)
  const vehicleCount = wholeNumber(vehiclesText, 1, MAX_VEHICLES)
  const valid = seed !== null && steps !== null && vehicleCount !== null
  const mayRun = role === 'PLANNER'
  const roads = map.kind === 'ready' ? map.roads : []

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (seed === null || steps === null || vehicleCount === null) {
      return
    }
    setRun({ kind: 'running' })
    try {
      const result = await runSimulation({ seed, steps, vehicleCount })
      setRunCount((count) => count + 1)
      setRun({ kind: 'done', result, runNumber: runCount + 1 })
    } catch (error) {
      setRun({ kind: 'failed', message: failureMessage(error) })
    }
  }

  return (
    <section aria-label="Simulation">
      <h2>Run a simulation</h2>
      <form onSubmit={handleSubmit} aria-label="Simulation settings">
        <p>
          <label htmlFor="simulation-seed">Seed</label>{' '}
          <input
            id="simulation-seed"
            type="text"
            inputMode="numeric"
            value={seedText}
            aria-invalid={seed === null}
            onChange={(event) => setSeedText(event.target.value)}
          />
        </p>
        <p>
          <label htmlFor="simulation-steps">Steps (1 to {MAX_STEPS})</label>{' '}
          <input
            id="simulation-steps"
            type="text"
            inputMode="numeric"
            value={stepsText}
            aria-invalid={steps === null}
            onChange={(event) => setStepsText(event.target.value)}
          />
        </p>
        <p>
          <label htmlFor="simulation-vehicles">Vehicles (1 to {MAX_VEHICLES})</label>{' '}
          <input
            id="simulation-vehicles"
            type="text"
            inputMode="numeric"
            value={vehiclesText}
            aria-invalid={vehicleCount === null}
            onChange={(event) => setVehiclesText(event.target.value)}
          />
        </p>
        {!valid && <p role="alert">Enter whole numbers within the limits shown.</p>}
        {!mayRun && <p>Only a planner can run a simulation.</p>}
        <button type="submit" disabled={!valid || !mayRun || run.kind === 'running'}>
          {run.kind === 'running' ? 'Running...' : 'Run simulation'}
        </button>
      </form>
      {run.kind === 'failed' && <p role="alert">{run.message}</p>}
      {map.kind === 'loading' && <p>Loading the map...</p>}
      {map.kind === 'failed' && <p role="alert">{map.message}</p>}
      {run.kind === 'done' ? (
        <SimulationPlayer key={run.runNumber} roads={roads} result={run.result} />
      ) : (
        map.kind === 'ready' && <SimulationCanvas roads={roads} vehicles={[]} time={0} />
      )}
    </section>
  )
}

export default SimulationPanel
