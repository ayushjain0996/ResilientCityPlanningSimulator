package ie.tcd.resilientcity.service.orchestration;

import java.util.Objects;

import ie.tcd.resilientcity.domain.QueuedRun;
import ie.tcd.resilientcity.domain.exception.InvalidSimulationInputException;
import ie.tcd.resilientcity.domain.exception.RecordsAccessException;
import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.port.in.ExecuteRunUseCase;
import ie.tcd.resilientcity.port.in.RunSimulationUseCase;

/**
 * Executes a run taken off the run queue by running it in the Simulation Engine, through the same orchestrator
 * that the REST endpoint uses. A queued run carries only its seed so far, so the number of steps and vehicles are
 * fixed defaults until a run carries its own inputs. The orchestrator saves the finished run in Records.
 */
public final class RunExecutor implements ExecuteRunUseCase {

    static final int DEFAULT_STEPS = 60;
    static final int DEFAULT_VEHICLE_COUNT = 30;

    private static final System.Logger LOGGER = System.getLogger(RunExecutor.class.getName());

    private final RunSimulationUseCase runSimulationUseCase;

    public RunExecutor(RunSimulationUseCase runSimulationUseCase) {
        this.runSimulationUseCase = Objects.requireNonNull(runSimulationUseCase, "runSimulationUseCase");
    }

    @Override
    public void executeRun(QueuedRun run) {
        LOGGER.log(System.Logger.Level.INFO, "Executing {0}", run);
        try {
            SimulationResult result = runSimulationUseCase.runSimulation(
                    new SimulationInput(run.seed(), DEFAULT_STEPS, DEFAULT_VEHICLE_COUNT));
            LOGGER.log(
                    System.Logger.Level.INFO,
                    "Run {0} finished: {1} vehicles over {2} steps",
                    run.runId().value(), result.vehicles().size(), result.steps());
        } catch (SimulationEngineUnavailableException
                | InvalidSimulationInputException
                | RecordsAccessException exception) {
            // The failure is logged and the job is finished. If it were rethrown, RabbitMQ would put the same
            // job back on the queue and the worker would try it again straight away, for ever.
            LOGGER.log(
                    System.Logger.Level.ERROR,
                    "Run " + run.runId().value() + " could not be simulated: " + exception.getMessage(),
                    exception);
        }
    }
}
