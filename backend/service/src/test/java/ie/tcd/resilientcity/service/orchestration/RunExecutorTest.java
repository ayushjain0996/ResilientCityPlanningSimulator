package ie.tcd.resilientcity.service.orchestration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import ie.tcd.resilientcity.domain.QueuedRun;
import ie.tcd.resilientcity.domain.RunId;
import ie.tcd.resilientcity.domain.ScenarioId;
import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.exception.RecordsAccessException;
import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.port.in.RunSimulationUseCase;
import org.junit.jupiter.api.Test;

class RunExecutorTest {

    private static final QueuedRun RUN = new QueuedRun(new RunId("77"), new ScenarioId("5"), new Seed(99));

    /** A hand-written fake of the orchestrator that remembers what it was asked. */
    private static final class FakeOrchestrator implements RunSimulationUseCase {

        private final List<SimulationInput> received = new ArrayList<>();

        @Override
        public SimulationResult runSimulation(SimulationInput input) {
            received.add(input);
            return new SimulationResult(input.seed(), input.steps(), List.of());
        }
    }

    @Test
    void runsTheQueuedRunsSeedInTheSimulationEngine() {
        FakeOrchestrator orchestrator = new FakeOrchestrator();

        new RunExecutor(orchestrator).executeRun(RUN);

        assertThat(orchestrator.received).containsExactly(
                new SimulationInput(new Seed(99), RunExecutor.DEFAULT_STEPS, RunExecutor.DEFAULT_VEHICLE_COUNT));
    }

    @Test
    void finishesTheJobWhenTheEngineIsUnavailableSoTheQueueDoesNotRedeliverItForEver() {
        RunSimulationUseCase failingOrchestrator = input -> {
            throw new SimulationEngineUnavailableException("down", null);
        };

        assertThatCode(() -> new RunExecutor(failingOrchestrator).executeRun(RUN)).doesNotThrowAnyException();
    }

    @Test
    void finishesTheJobWhenTheRunCannotBeSavedSoTheQueueDoesNotRedeliverItForEver() {
        RunSimulationUseCase failingOrchestrator = input -> {
            throw new RecordsAccessException("database is down", null);
        };

        assertThatCode(() -> new RunExecutor(failingOrchestrator).executeRun(RUN)).doesNotThrowAnyException();
    }

    @Test
    void finishesTheJobWhenTheSeedIsTooLargeForTheEngine() {
        QueuedRun hugeSeed = new QueuedRun(new RunId("78"), new ScenarioId("5"), new Seed(Long.MAX_VALUE));

        assertThatCode(() -> new RunExecutor(new FakeOrchestrator()).executeRun(hugeSeed))
                .doesNotThrowAnyException();
    }

    @Test
    void doesNotHideABugBehindTheEngineFailureHandling() {
        RunSimulationUseCase brokenOrchestrator = input -> {
            throw new IllegalStateException("a bug");
        };

        assertThatThrownBy(() -> new RunExecutor(brokenOrchestrator).executeRun(RUN))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsAMissingOrchestrator() {
        assertThatThrownBy(() -> new RunExecutor(null)).isInstanceOf(NullPointerException.class);
    }
}
