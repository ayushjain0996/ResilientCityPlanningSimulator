package ie.tcd.resilientcity.service.orchestration;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

import ie.tcd.resilientcity.domain.RunId;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.domain.simulation.SimulationRun;
import ie.tcd.resilientcity.port.in.RunSimulationUseCase;
import ie.tcd.resilientcity.port.out.RunSimulationPort;
import ie.tcd.resilientcity.port.out.SaveRunRecordsPort;

/**
 * The smallest version of the Simulation Orchestrator: it passes a simulation to the Simulation Engine, saves the
 * finished run with its seed in Records, and returns the result. Routing to use-case managers and the Analyser will
 * be added to it.
 */
public final class SimulationOrchestrator implements RunSimulationUseCase {

    private static final System.Logger LOGGER = System.getLogger(SimulationOrchestrator.class.getName());

    private final RunSimulationPort runSimulationPort;
    private final SaveRunRecordsPort saveRunRecordsPort;
    private final Clock clock;

    /**
     * Creates the orchestrator.
     *
     * @param runSimulationPort runs simulations in the Simulation Engine
     * @param saveRunRecordsPort saves finished runs in Records
     * @param clock gives the time a run finished
     */
    public SimulationOrchestrator(
            RunSimulationPort runSimulationPort,
            SaveRunRecordsPort saveRunRecordsPort,
            Clock clock) {
        this.runSimulationPort = Objects.requireNonNull(runSimulationPort, "runSimulationPort");
        this.saveRunRecordsPort = Objects.requireNonNull(saveRunRecordsPort, "saveRunRecordsPort");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public SimulationResult runSimulation(SimulationInput input) {
        SimulationResult result = runSimulationPort.runSimulation(Objects.requireNonNull(input, "input"));
        RunId runId = saveRunRecordsPort.saveRunRecords(
                new SimulationRun(input, result.vehicles().size(), Instant.now(clock)));
        LOGGER.log(System.Logger.Level.INFO, "Saved run {0} with seed {1}", runId.value(), input.seed().value());
        return result;
    }
}
