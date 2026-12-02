import { describe, expect, it } from 'vitest'
import { makeProjection, positionAt, vehicleColour } from './animation'

const TRACK = [
  { latitude: 28.6, longitude: 77.2 },
  { latitude: 28.602, longitude: 77.2 },
  { latitude: 28.602, longitude: 77.204 },
]

describe('positionAt', () => {
  it('returnsTheStartingPositionAtTimeZero', () => {
    expect(positionAt(TRACK, 0)).toEqual(TRACK[0])
  })

  it('returnsTheExactPositionAtAWholeStep', () => {
    expect(positionAt(TRACK, 1)).toEqual(TRACK[1])
  })

  it('glidesAlongTheLineBetweenTwoSteps', () => {
    const halfway = positionAt(TRACK, 1.5)

    expect(halfway?.latitude).toBeCloseTo(28.602)
    expect(halfway?.longitude).toBeCloseTo(77.202)
  })

  it('staysAtTheLastPositionAfterTheEnd', () => {
    expect(positionAt(TRACK, 99)).toEqual(TRACK[2])
  })

  it('staysAtTheStartBeforeTheBeginning', () => {
    expect(positionAt(TRACK, -3)).toEqual(TRACK[0])
  })

  it('handlesATrackWithOnePosition', () => {
    expect(positionAt([TRACK[0]], 5)).toEqual(TRACK[0])
  })

  it('returnsNothingForATrackWithNoPositions', () => {
    expect(positionAt([], 1)).toBeNull()
  })
})

describe('makeProjection', () => {
  const projection = makeProjection(TRACK, 900, 700, 16)

  it('returnsNothingWhenThereAreNoPoints', () => {
    expect(makeProjection([], 900, 700, 16)).toBeNull()
  })

  it('fitsTheCanvasWithinTheLimits', () => {
    expect(projection).not.toBeNull()
    expect(projection!.width).toBeLessThanOrEqual(900)
    expect(projection!.height).toBeLessThanOrEqual(700)
  })

  it('putsNorthAtTheTop', () => {
    const south = projection!.project(TRACK[0])
    const north = projection!.project(TRACK[1])

    expect(north.y).toBeLessThan(south.y)
  })

  it('putsEastToTheRight', () => {
    const west = projection!.project(TRACK[1])
    const east = projection!.project(TRACK[2])

    expect(east.x).toBeGreaterThan(west.x)
  })

  it('keepsEveryPointInsideThePadding', () => {
    for (const position of TRACK) {
      const { x, y } = projection!.project(position)
      expect(x).toBeGreaterThanOrEqual(16 - 0.001)
      expect(x).toBeLessThanOrEqual(projection!.width - 16 + 0.001)
      expect(y).toBeGreaterThanOrEqual(16 - 0.001)
      expect(y).toBeLessThanOrEqual(projection!.height - 16 + 0.001)
    }
  })

  it('shortensLongitudeSoThatRoadsKeepTheirRealShape', () => {
    // 0.002 degrees north and 0.002 degrees east are not the same distance: east is shorter by cos(latitude).
    const square = makeProjection(
      [
        { latitude: 28.6, longitude: 77.2 },
        { latitude: 28.602, longitude: 77.202 },
      ],
      900,
      700,
      0,
    )!
    const start = square.project({ latitude: 28.6, longitude: 77.2 })
    const corner = square.project({ latitude: 28.602, longitude: 77.202 })

    const eastWidth = corner.x - start.x
    const northHeight = start.y - corner.y
    expect(eastWidth / northHeight).toBeCloseTo(Math.cos((28.601 * Math.PI) / 180), 2)
  })
})

describe('vehicleColour', () => {
  it('givesEachVehicleADifferentColour', () => {
    const colours = [0, 1, 2, 3].map((index) => vehicleColour(index, 4))

    expect(new Set(colours).size).toBe(4)
  })

  it('copesWithNoVehicles', () => {
    expect(vehicleColour(0, 0)).toMatch(/^hsl\(/)
  })
})
