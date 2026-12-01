package ie.tcd.resilientcity.port.out;

import ie.tcd.resilientcity.domain.simulation.RoadNetwork;

/**
 * Asks the Simulation Engine for the road network it simulates on. Used by every use case that shows a
 * simulation on a map.
 */
public interface LoadRoadNetworkPort {

    /**
     * Loads the road network from the Simulation Engine.
     *
     * @return the roads, never {@code null}
     * @throws ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException if the engine cannot be
     *         reached or has no map
     */
    RoadNetwork loadRoadNetwork();
}
