package ie.tcd.resilientcity.service.orchestration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.Road;
import ie.tcd.resilientcity.domain.simulation.RoadNetwork;
import ie.tcd.resilientcity.port.out.LoadRoadNetworkPort;
import org.junit.jupiter.api.Test;

class RoadNetworkProviderTest {

    private static final RoadNetwork NETWORK = new RoadNetwork(
            List.of(new Road(List.of(new Position(28.6, 77.2), new Position(28.601, 77.201)))));

    @Test
    void returnsTheRoadNetworkTheEngineHas() {
        RoadNetworkProvider provider = new RoadNetworkProvider(() -> NETWORK);

        assertThat(provider.getRoadNetwork()).isEqualTo(NETWORK);
    }

    @Test
    void letsAnEngineFailureReachTheCaller() {
        LoadRoadNetworkPort failingEngine = () -> {
            throw new SimulationEngineUnavailableException("down", null);
        };
        RoadNetworkProvider provider = new RoadNetworkProvider(failingEngine);

        assertThatThrownBy(provider::getRoadNetwork).isInstanceOf(SimulationEngineUnavailableException.class);
    }

    @Test
    void rejectsAMissingPort() {
        assertThatThrownBy(() -> new RoadNetworkProvider(null)).isInstanceOf(NullPointerException.class);
    }
}
