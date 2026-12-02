package ie.tcd.resilientcity.service.orchestration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import ie.tcd.resilientcity.domain.RunId;
import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.exception.RecordsAccessException;
import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.domain.simulation.SimulationRun;
import ie.tcd.resilientcity.domain.simulation.VehicleTrack;
import ie.tcd.resilientcity.port.out.RunSimulationPort;
import ie.tcd.resilientcity.port.out.SaveRunRecordsPort;
import org.junit.jupiter.api.Test;

class SimulationOrchestratorTest {

    private static final SimulationInput INPUT = new SimulationInput(new Seed(15), 2, 1);
    private static final Instant NOW = Instant.parse("2026-12-02T10:15:30Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** A hand-written fake of the Simulation Engine that remembers what it was asked. */
    private static final class FakeEngine implements RunSimulationPort {

        private final List<SimulationInput> received = new ArrayList<>();
        private final SimulationResult result = new SimulationResult(
                new Seed(15),
                2,
                List.of(new VehicleTrack(1, List.of(new Position(28.6, 77.2), new Position(28.7, 77.3)))));

        @Override
        public SimulationResult runSimulation(SimulationInput input) {
            received.add(input);
            return result;
        }
    }

    /** A hand-written fake of Records that remembers what it saved. */
    private static final class FakeRecords implements SaveRunRecordsPort {

        private final List<SimulationRun> saved = new ArrayList<>();

        @Override
        public RunId saveRunRecords(SimulationRun run) {
            saved.add(run);
            return new RunId(String.valueOf(saved.size()));
        }
    }

    @Test
    void passesTheSimulationToTheEngineAndReturnsItsResult() {
        FakeEngine engine = new FakeEngine();
        SimulationOrchestrator orchestrator = new SimulationOrchestrator(engine, new FakeRecords(), CLOCK);

        SimulationResult result = orchestrator.runSimulation(INPUT);

        assertThat(engine.received).containsExactly(INPUT);
        assertThat(result).isEqualTo(engine.result);
    }

    @Test
    void savesTheFinishedRunWithItsInputsSeedAndCompletionTime() {
        FakeRecords records = new FakeRecords();
        SimulationOrchestrator orchestrator = new SimulationOrchestrator(new FakeEngine(), records, CLOCK);

        orchestrator.runSimulation(INPUT);

        assertThat(records.saved).containsExactly(new SimulationRun(INPUT, 1, NOW));
    }

    @Test
    void savesNothingWhenTheEngineFails() {
        RunSimulationPort failingEngine = input -> {
            throw new SimulationEngineUnavailableException("down", null);
        };
        FakeRecords records = new FakeRecords();
        SimulationOrchestrator orchestrator = new SimulationOrchestrator(failingEngine, records, CLOCK);

        assertThatThrownBy(() -> orchestrator.runSimulation(INPUT))
                .isInstanceOf(SimulationEngineUnavailableException.class);
        assertThat(records.saved).isEmpty();
    }

    @Test
    void letsARecordsFailureReachTheCaller() {
        SaveRunRecordsPort failingRecords = run -> {
            throw new RecordsAccessException("database is down", null);
        };
        SimulationOrchestrator orchestrator = new SimulationOrchestrator(new FakeEngine(), failingRecords, CLOCK);

        assertThatThrownBy(() -> orchestrator.runSimulation(INPUT)).isInstanceOf(RecordsAccessException.class);
    }

    @Test
    void rejectsAMissingInput() {
        SimulationOrchestrator orchestrator = new SimulationOrchestrator(new FakeEngine(), new FakeRecords(), CLOCK);

        assertThatThrownBy(() -> orchestrator.runSimulation(null)).isInstanceOf(NullPointerException.class);
    }
}
