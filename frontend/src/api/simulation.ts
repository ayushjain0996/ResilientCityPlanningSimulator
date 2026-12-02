import { api, ApiError } from './client'

export type SimulationRequest = {
  seed: number
  steps: number
  vehicleCount: number
}

export type PositionResponse = {
  latitude: number
  longitude: number
}

export type VehicleResponse = {
  vehicleId: number
  positions: PositionResponse[]
}

export type SimulationResponse = {
  seed: number
  steps: number
  vehicleCount: number
  vehicles: VehicleResponse[]
}

export type RoadResponse = {
  positions: PositionResponse[]
}

export type RoadNetworkResponse = {
  roads: RoadResponse[]
}

// The roads of the city that the simulation runs on, each as a line, so that the page can draw the map.
export async function getRoadNetwork(): Promise<RoadNetworkResponse> {
  const response = await api('/api/road-network')
  if (!response.ok) {
    throw new ApiError(response.status)
  }
  return (await response.json()) as RoadNetworkResponse
}

// The simulation runs in the Simulation Engine. The UI asks the backend, which asks the engine and passes the
// result back, so the UI never talks to the engine itself.
export async function runSimulation(request: SimulationRequest): Promise<SimulationResponse> {
  const response = await api('/api/simulations', { method: 'POST', body: JSON.stringify(request) })
  if (!response.ok) {
    throw new ApiError(response.status)
  }
  return (await response.json()) as SimulationResponse
}
