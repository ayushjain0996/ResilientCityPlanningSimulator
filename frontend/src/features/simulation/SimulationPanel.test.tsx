import { fireEvent, render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../api/client'
import { getRoadNetwork, runSimulation, type SimulationResponse } from '../../api/simulation'
import SimulationPanel from './SimulationPanel'

vi.mock('../../api/simulation')

const MAP = {
  roads: [
    {
      positions: [
        { latitude: 28.6, longitude: 77.2 },
        { latitude: 28.604, longitude: 77.205 },
      ],
    },
  ],
}

const RESULT: SimulationResponse = {
  seed: 99,
  steps: 5,
  vehicleCount: 3,
  vehicles: [
    {
      vehicleId: 1,
      positions: [
        { latitude: 28.6, longitude: 77.2 },
        { latitude: 28.601, longitude: 77.2 },
        { latitude: 28.602, longitude: 77.2 },
        { latitude: 28.603, longitude: 77.2 },
        { latitude: 28.604, longitude: 77.2 },
        { latitude: 28.604, longitude: 77.205 },
      ],
    },
  ],
}

function setValue(label: string, value: string) {
  fireEvent.change(screen.getByLabelText(new RegExp(`^${label}`)), { target: { value } })
}

async function run() {
  fireEvent.click(screen.getByRole('button', { name: 'Run simulation' }))
}

describe('SimulationPanel', () => {
  beforeEach(() => {
    vi.mocked(getRoadNetwork).mockReset().mockResolvedValue(MAP)
    vi.mocked(runSimulation).mockReset()
  })

  it('startsWithDefaultValues', () => {
    render(<SimulationPanel role="PLANNER" />)

    expect(screen.getByLabelText('Seed')).toHaveValue('15')
    expect(screen.getByLabelText(/^Steps/)).toHaveValue('60')
    expect(screen.getByLabelText(/^Vehicles/)).toHaveValue('30')
    expect(screen.getByRole('button', { name: 'Run simulation' })).toBeEnabled()
  })

  it('showsTheMapBeforeAnySimulationHasRun', async () => {
    render(<SimulationPanel role="PLANNER" />)

    expect(screen.getByText('Loading the map...')).toBeInTheDocument()
    expect(await screen.findByRole('img', { name: 'Map of the city with 0 vehicles' })).toBeInTheDocument()
    expect(screen.queryByText('Loading the map...')).not.toBeInTheDocument()
    expect(runSimulation).not.toHaveBeenCalled()
  })

  it('letsAnyRoleSeeTheMap', async () => {
    render(<SimulationPanel role="AUDITOR" />)

    expect(await screen.findByRole('img', { name: /Map of the city/ })).toBeInTheDocument()
  })

  it('runsTheSimulationWithTheEnteredValuesAndPlaysIt', async () => {
    vi.mocked(runSimulation).mockResolvedValue(RESULT)
    render(<SimulationPanel role="PLANNER" />)
    await screen.findByRole('img', { name: /Map of the city/ })

    setValue('Seed', '99')
    setValue('Steps', '5')
    setValue('Vehicles', '3')
    await run()

    expect(await screen.findByText(/Seed 99 · 5 steps · 3 vehicles/)).toBeInTheDocument()
    expect(runSimulation).toHaveBeenCalledWith({ seed: 99, steps: 5, vehicleCount: 3 })
    expect(screen.getByRole('img', { name: 'Map of the city with 1 vehicles' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Pause' })).toBeInTheDocument() // it starts playing at once
    expect(screen.getByRole('button', { name: 'Restart' })).toBeInTheDocument()
  })

  it('canPauseAndResumeThePlayback', async () => {
    vi.mocked(runSimulation).mockResolvedValue(RESULT)
    render(<SimulationPanel role="PLANNER" />)
    await run()
    fireEvent.click(await screen.findByRole('button', { name: 'Pause' }))

    expect(screen.getByRole('button', { name: 'Play' })).toBeInTheDocument()
  })

  it('startsANewPlaybackWhenTheSimulationRunsAgain', async () => {
    vi.mocked(runSimulation).mockResolvedValue(RESULT)
    render(<SimulationPanel role="PLANNER" />)
    await run()
    fireEvent.click(await screen.findByRole('button', { name: 'Pause' }))

    await run()

    expect(await screen.findByRole('button', { name: 'Pause' })).toBeInTheDocument()
    expect(runSimulation).toHaveBeenCalledTimes(2)
  })

  it('disablesTheButtonWhileTheSimulationRuns', async () => {
    vi.mocked(runSimulation).mockReturnValue(new Promise(() => {}))
    render(<SimulationPanel role="PLANNER" />)

    await run()

    expect(await screen.findByRole('button', { name: 'Running...' })).toBeDisabled()
  })

  it('disablesTheButtonAndExplainsWhenAValueIsOutOfRange', () => {
    render(<SimulationPanel role="PLANNER" />)

    setValue('Steps', '0')

    expect(screen.getByRole('button', { name: 'Run simulation' })).toBeDisabled()
    expect(screen.getByRole('alert')).toHaveTextContent('Enter whole numbers within the limits')
  })

  it('refusesALetterWhereANumberIsExpected', () => {
    render(<SimulationPanel role="PLANNER" />)

    setValue('Seed', 'abc')

    expect(screen.getByRole('button', { name: 'Run simulation' })).toBeDisabled()
  })

  it('letsOnlyAPlannerRunASimulation', () => {
    render(<SimulationPanel role="AUDITOR" />)

    expect(screen.getByRole('button', { name: 'Run simulation' })).toBeDisabled()
    expect(screen.getByText('Only a planner can run a simulation.')).toBeInTheDocument()
  })

  it('doesNotLetAUserWithoutARoleRun', () => {
    render(<SimulationPanel role={null} />)

    expect(screen.getByRole('button', { name: 'Run simulation' })).toBeDisabled()
  })

  it('tellsTheUserWhenTheEngineIsUnavailable', async () => {
    vi.mocked(runSimulation).mockRejectedValue(new ApiError(502))
    render(<SimulationPanel role="PLANNER" />)

    await run()

    expect(await screen.findByText(/simulation engine could not run/)).toBeInTheDocument()
  })

  it('tellsTheUserWhenTheSessionIsRejected', async () => {
    vi.mocked(runSimulation).mockRejectedValue(new ApiError(401))
    render(<SimulationPanel role="PLANNER" />)

    await run()

    expect(await screen.findByText(/Sign out and sign in again/)).toBeInTheDocument()
  })

  it('tellsTheUserWhenTheBackendRefusesTheirRole', async () => {
    vi.mocked(runSimulation).mockRejectedValue(new ApiError(403))
    render(<SimulationPanel role="PLANNER" />)

    await run()

    expect(await screen.findByRole('alert')).toHaveTextContent('Only a planner can run a simulation.')
  })

  it('tellsTheUserWhenTheBackendCannotBeReached', async () => {
    vi.mocked(runSimulation).mockRejectedValue(new TypeError('Failed to fetch'))
    render(<SimulationPanel role="PLANNER" />)

    await run()

    expect(await screen.findByRole('alert')).toHaveTextContent('The backend could not be reached.')
  })

  it('tellsTheUserWhenTheMapIsNotAvailableBecauseTheEngineIsDown', async () => {
    vi.mocked(getRoadNetwork).mockRejectedValue(new ApiError(502))

    render(<SimulationPanel role="PLANNER" />)

    expect(await screen.findByRole('alert')).toHaveTextContent('The map is not available')
    expect(screen.queryByRole('img')).not.toBeInTheDocument()
  })

  it('tellsAUserWithoutARoleThatTheMapIsNotAvailable', async () => {
    vi.mocked(getRoadNetwork).mockRejectedValue(new ApiError(403))

    render(<SimulationPanel role={null} />)

    expect(await screen.findByRole('alert')).toHaveTextContent('no role yet')
  })

  it('stillAllowsARunWhenTheMapFailedToLoad', async () => {
    vi.mocked(getRoadNetwork).mockRejectedValue(new ApiError(502))
    vi.mocked(runSimulation).mockResolvedValue(RESULT)
    render(<SimulationPanel role="PLANNER" />)
    await screen.findByText(/The map is not available/)

    await run()

    expect(await screen.findByText(/Seed 99 · 5 steps · 3 vehicles/)).toBeInTheDocument()
  })
})
