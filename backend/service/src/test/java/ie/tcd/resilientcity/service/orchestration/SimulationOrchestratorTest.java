package ie.tcd.resilientcity.service.orchestration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.domain.simulation.VehicleTrack;
import ie.tcd.resilientcity.port.out.RunSimulationPort;
import org.junit.jupiter.api.Test;

class SimulationOrchestratorTest {

    private static final SimulationInput INPUT = new SimulationInput(new Seed(15), 2, 1);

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

    @Test
    void passesTheSimulationToTheEngineAndReturnsItsResult() {
        FakeEngine engine = new FakeEngine();
        SimulationOrchestrator orchestrator = new SimulationOrchestrator(engine);

        SimulationResult result = orchestrator.runSimulation(INPUT);

        assertThat(engine.received).containsExactly(INPUT);
        assertThat(result).isEqualTo(engine.result);
    }

    @Test
    void letsAnEngineFailureReachTheCaller() {
        RunSimulationPort failingEngine = input -> {
            throw new SimulationEngineUnavailableException("down", null);
        };
        SimulationOrchestrator orchestrator = new SimulationOrchestrator(failingEngine);

        assertThatThrownBy(() -> orchestrator.runSimulation(INPUT))
                .isInstanceOf(SimulationEngineUnavailableException.class);
    }

    @Test
    void rejectsAMissingInput() {
        SimulationOrchestrator orchestrator = new SimulationOrchestrator(new FakeEngine());

        assertThatThrownBy(() -> orchestrator.runSimulation(null)).isInstanceOf(NullPointerException.class);
    }
}
