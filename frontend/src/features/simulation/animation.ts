import type { PositionResponse } from '../../api/simulation'

export type Point = { x: number; y: number }

export type Projection = {
  width: number
  height: number
  project: (position: PositionResponse) => Point
}

// Where a vehicle is at a moment in the simulation. A whole number is the position after that many steps, and
// a number in between is a point on the straight line between two steps, so the vehicle glides instead of jumping.
export function positionAt(positions: PositionResponse[], time: number): PositionResponse | null {
  const last = positions.length - 1
  if (last < 0) {
    return null
  }
  const clamped = Math.min(Math.max(time, 0), last)
  const index = Math.min(Math.floor(clamped), last)
  const from = positions[index]
  const to = positions[Math.min(index + 1, last)]
  const fraction = clamped - index
  return {
    latitude: from.latitude + (to.latitude - from.latitude) * fraction,
    longitude: from.longitude + (to.longitude - from.longitude) * fraction,
  }
}

// Turns latitude and longitude into canvas pixels. North is up, and longitude is shortened by the cosine of the
// latitude, so the roads keep their real shape. The canvas is sized to fit the area, within the given limits.
export function makeProjection(
  positions: PositionResponse[],
  maxWidth: number,
  maxHeight: number,
  padding: number,
): Projection | null {
  if (positions.length === 0) {
    return null
  }
  let minLatitude = Infinity
  let maxLatitude = -Infinity
  let minLongitude = Infinity
  let maxLongitude = -Infinity
  for (const position of positions) {
    minLatitude = Math.min(minLatitude, position.latitude)
    maxLatitude = Math.max(maxLatitude, position.latitude)
    minLongitude = Math.min(minLongitude, position.longitude)
    maxLongitude = Math.max(maxLongitude, position.longitude)
  }
  const shrink = Math.cos(((minLatitude + maxLatitude) / 2) * (Math.PI / 180))
  const widthSpan = Math.max((maxLongitude - minLongitude) * shrink, 1e-9)
  const heightSpan = Math.max(maxLatitude - minLatitude, 1e-9)
  const scale = Math.min((maxWidth - 2 * padding) / widthSpan, (maxHeight - 2 * padding) / heightSpan)
  const width = Math.ceil(widthSpan * scale + 2 * padding)
  const height = Math.ceil(heightSpan * scale + 2 * padding)

  return {
    width,
    height,
    project: (position) => ({
      x: padding + (position.longitude - minLongitude) * shrink * scale,
      y: height - padding - (position.latitude - minLatitude) * scale,
    }),
  }
}

// Gives each vehicle its own colour, spread evenly around the colour wheel.
export function vehicleColour(index: number, count: number): string {
  return `hsl(${Math.round((index * 360) / Math.max(count, 1))}, 75%, 42%)`
}
