package ie.tcd.resilientcity.port.in;

import ie.tcd.resilientcity.domain.simulation.RoadNetwork;

/**
 * Returns the roads of the city that the simulation runs on, so that the UI can draw the city and the
 * vehicles on it. Used in every use case that shows a simulation on a map.
 */
public interface GetRoadNetworkUseCase {

    /**
     * Returns the road network.
     *
     * @return the roads, never {@code null}
     * @throws ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException if the Simulation Engine
     *         cannot be reached or has no map
     */
    RoadNetwork getRoadNetwork();
}
