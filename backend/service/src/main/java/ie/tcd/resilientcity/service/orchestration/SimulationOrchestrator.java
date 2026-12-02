package ie.tcd.resilientcity.service.orchestration;

import java.util.Objects;

import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.port.in.RunSimulationUseCase;
import ie.tcd.resilientcity.port.out.RunSimulationPort;

/**
 * The smallest version of the Simulation Orchestrator: it passes a simulation to the Simulation Engine and
 * returns the result. Routing to use-case managers, saving runs and the Analyser will be added to it.
 */
public final class SimulationOrchestrator implements RunSimulationUseCase {

    private final RunSimulationPort runSimulationPort;

    public SimulationOrchestrator(RunSimulationPort runSimulationPort) {
        this.runSimulationPort = Objects.requireNonNull(runSimulationPort, "runSimulationPort");
    }

    @Override
    public SimulationResult runSimulation(SimulationInput input) {
        return runSimulationPort.runSimulation(Objects.requireNonNull(input, "input"));
    }
}
