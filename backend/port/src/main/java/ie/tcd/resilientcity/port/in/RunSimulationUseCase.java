package ie.tcd.resilientcity.port.in;

import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;

/**
 * Runs a simulation and returns its result, so that the UI can show it. Used by the thin slice to show that the
 * UI, the backend and the Simulation Engine work together. It waits for the result; starting a run through the
 * queue and polling for its status will replace it.
 */
public interface RunSimulationUseCase {

    /**
     * Runs the simulation.
     *
     * @param input what to simulate, never {@code null}
     * @return the result, never {@code null}
     * @throws ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException if the Simulation Engine
     *         cannot be reached or does not answer properly
     */
    SimulationResult runSimulation(SimulationInput input);
}
