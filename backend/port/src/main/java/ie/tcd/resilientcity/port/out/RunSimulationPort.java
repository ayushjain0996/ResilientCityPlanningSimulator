package ie.tcd.resilientcity.port.out;

import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;

/**
 * Asks the Simulation Engine to run a simulation. Used by the Simulation Orchestrator in every use case that
 * simulates, and the only way the backend reaches the engine.
 */
public interface RunSimulationPort {

    /**
     * Runs the simulation in the Simulation Engine and waits for its result.
     *
     * @param input what to simulate, never {@code null}
     * @return the result, never {@code null}
     * @throws ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException if the engine cannot be
     *         reached or does not answer properly
     */
    SimulationResult runSimulation(SimulationInput input);
}
