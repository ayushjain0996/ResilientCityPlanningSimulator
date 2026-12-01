import { useEffect, useMemo, useRef } from 'react'
import type { RoadResponse, VehicleResponse } from '../../api/simulation'
import { makeProjection, positionAt, vehicleColour } from './animation'

const MAX_WIDTH = 900
const MAX_HEIGHT = 700
const PADDING = 16
const TRAIL_STEPS = 6
const BACKGROUND_COLOUR = '#f6f6f2'
const ROAD_COLOUR = '#b9b9b0'

type SimulationCanvasProps = {
  roads: RoadResponse[]
  vehicles: VehicleResponse[]
  time: number
}

// Draws the city's roads, then every vehicle at the given moment of the simulation, with a short trail behind it.
// With no vehicles it draws only the map.
function SimulationCanvas({ roads, vehicles, time }: SimulationCanvasProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null)

  // The picture is fitted to the roads, or to the vehicles when there is no map.
  const projection = useMemo(() => {
    const points = roads.length > 0 ? roads.flatMap((road) => road.positions) : vehicles.flatMap((v) => v.positions)
    return makeProjection(points, MAX_WIDTH, MAX_HEIGHT, PADDING)
  }, [roads, vehicles])

  // The roads never change, so they are drawn once into a hidden canvas that each frame copies from.
  const roadLayer = useMemo(() => {
    if (projection === null) {
      return null
    }
    const layer = document.createElement('canvas')
    layer.width = projection.width
    layer.height = projection.height
    const context = layer.getContext('2d')
    if (!context) {
      return null
    }
    context.strokeStyle = ROAD_COLOUR
    context.lineWidth = 1.3
    context.lineJoin = 'round'
    for (const road of roads) {
      context.beginPath()
      road.positions.forEach((position, index) => {
        const { x, y } = projection.project(position)
        if (index === 0) {
          context.moveTo(x, y)
        } else {
          context.lineTo(x, y)
        }
      })
      context.stroke()
    }
    return layer
  }, [roads, projection])

  useEffect(() => {
    const context = canvasRef.current?.getContext('2d')
    if (!context || projection === null) {
      return
    }
    context.fillStyle = BACKGROUND_COLOUR
    context.fillRect(0, 0, projection.width, projection.height)
    if (roadLayer !== null) {
      context.drawImage(roadLayer, 0, 0)
    }

    vehicles.forEach((vehicle, index) => {
      const colour = vehicleColour(index, vehicles.length)
      const now = positionAt(vehicle.positions, time)
      if (now === null) {
        return
      }

      // The trail: the last few steps the vehicle has driven, ending at where it is now.
      const firstTrailStep = Math.max(0, Math.floor(time) - TRAIL_STEPS)
      context.strokeStyle = colour
      context.globalAlpha = 0.55
      context.lineWidth = 2.5
      context.lineCap = 'round'
      context.beginPath()
      const start = projection.project(vehicle.positions[Math.min(firstTrailStep, vehicle.positions.length - 1)])
      context.moveTo(start.x, start.y)
      for (let step = firstTrailStep + 1; step <= Math.floor(time) && step < vehicle.positions.length; step++) {
        const point = projection.project(vehicle.positions[step])
        context.lineTo(point.x, point.y)
      }
      const head = projection.project(now)
      context.lineTo(head.x, head.y)
      context.stroke()
      context.globalAlpha = 1

      context.fillStyle = colour
      context.strokeStyle = '#ffffff'
      context.lineWidth = 1.5
      context.beginPath()
      context.arc(head.x, head.y, 4.5, 0, 2 * Math.PI)
      context.fill()
      context.stroke()
    })
  }, [projection, roadLayer, vehicles, time])

  if (projection === null) {
    return null
  }
  return (
    <canvas
      ref={canvasRef}
      role="img"
      aria-label={`Map of the city with ${vehicles.length} vehicles`}
      width={projection.width}
      height={projection.height}
      style={{ maxWidth: '100%', height: 'auto', border: '1px solid #888' }}
    />
  )
}

export default SimulationCanvas
