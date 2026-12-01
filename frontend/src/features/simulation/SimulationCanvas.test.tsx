import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import SimulationCanvas from './SimulationCanvas'

function stubCanvasContext() {
  const context = {
    fillStyle: '',
    strokeStyle: '',
    lineWidth: 0,
    lineJoin: '',
    lineCap: '',
    globalAlpha: 1,
    fillRect: vi.fn(),
    drawImage: vi.fn(),
    beginPath: vi.fn(),
    moveTo: vi.fn(),
    lineTo: vi.fn(),
    stroke: vi.fn(),
    arc: vi.fn(),
    fill: vi.fn(),
  }
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(
    context as unknown as CanvasRenderingContext2D,
  )
  return context
}

// Two crossing roads, which fix the area the picture covers.
const ROADS = [
  {
    positions: [
      { latitude: 28.6, longitude: 77.2 },
      { latitude: 28.604, longitude: 77.2 },
    ],
  },
  {
    positions: [
      { latitude: 28.6, longitude: 77.2 },
      { latitude: 28.6, longitude: 77.205 },
    ],
  },
]

const VEHICLES = [
  {
    vehicleId: 1,
    positions: [
      { latitude: 28.6, longitude: 77.2 },
      { latitude: 28.604, longitude: 77.2 },
      { latitude: 28.604, longitude: 77.205 },
    ],
  },
  {
    vehicleId: 2,
    positions: [
      { latitude: 28.6, longitude: 77.205 },
      { latitude: 28.6, longitude: 77.2 },
      { latitude: 28.604, longitude: 77.2 },
    ],
  },
]

describe('SimulationCanvas', () => {
  it('describesTheMapAndTheNumberOfVehiclesForAssistiveTechnology', () => {
    render(<SimulationCanvas roads={ROADS} vehicles={VEHICLES} time={0} />)

    expect(screen.getByRole('img', { name: 'Map of the city with 2 vehicles' })).toBeInTheDocument()
  })

  it('drawsNothingWhenThereIsNeitherAMapNorAVehicle', () => {
    render(<SimulationCanvas roads={[]} vehicles={[]} time={0} />)

    expect(screen.queryByRole('img')).not.toBeInTheDocument()
  })

  it('drawsEachRoadOnceIntoTheHiddenLayerAndCopiesItOntoTheCanvas', () => {
    const context = stubCanvasContext()

    render(<SimulationCanvas roads={ROADS} vehicles={[]} time={0} />)

    expect(context.moveTo).toHaveBeenCalledTimes(2) // one line for each road
    expect(context.lineTo).toHaveBeenCalledTimes(2)
    expect(context.drawImage).toHaveBeenCalledTimes(1)
  })

  it('drawsOneDotForEachVehicle', () => {
    const context = stubCanvasContext()

    render(<SimulationCanvas roads={ROADS} vehicles={VEHICLES} time={0.5} />)

    expect(context.arc).toHaveBeenCalledTimes(2)
  })

  it('movesTheDotsAsTimePasses', () => {
    const context = stubCanvasContext()
    const { rerender } = render(<SimulationCanvas roads={ROADS} vehicles={[VEHICLES[0]]} time={0} />)
    const [startX, startY] = context.arc.mock.calls.at(-1) as number[]

    rerender(<SimulationCanvas roads={ROADS} vehicles={[VEHICLES[0]]} time={1} />)
    const [nextX, nextY] = context.arc.mock.calls.at(-1) as number[]

    expect(nextX).toBeCloseTo(startX) // the first move is due north, so x does not change
    expect(nextY).toBeLessThan(startY) // and north is up the canvas
  })

  it('glidesHalfwayBetweenTwoStepsAtAHalf', () => {
    const context = stubCanvasContext()
    const { rerender } = render(<SimulationCanvas roads={ROADS} vehicles={[VEHICLES[0]]} time={0} />)
    const [, startY] = context.arc.mock.calls.at(-1) as number[]
    rerender(<SimulationCanvas roads={ROADS} vehicles={[VEHICLES[0]]} time={1} />)
    const [, endY] = context.arc.mock.calls.at(-1) as number[]

    rerender(<SimulationCanvas roads={ROADS} vehicles={[VEHICLES[0]]} time={0.5} />)
    const [, middleY] = context.arc.mock.calls.at(-1) as number[]

    expect(middleY).toBeCloseTo((startY + endY) / 2)
  })

  it('givesEachVehicleItsOwnColour', () => {
    const context = stubCanvasContext()
    const colours: string[] = []
    context.fill.mockImplementation(() => {
      colours.push(context.fillStyle)
    })

    render(<SimulationCanvas roads={ROADS} vehicles={VEHICLES} time={1} />)

    expect(new Set(colours).size).toBe(2)
  })

  it('fitsTheCanvasToTheVehiclesWhenThereIsNoMap', () => {
    stubCanvasContext()

    render(<SimulationCanvas roads={[]} vehicles={VEHICLES} time={0} />)

    expect(screen.getByRole('img')).toBeInTheDocument()
  })
})
