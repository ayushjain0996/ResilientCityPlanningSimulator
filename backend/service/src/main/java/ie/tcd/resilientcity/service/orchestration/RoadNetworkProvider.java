package ie.tcd.resilientcity.service.orchestration;

import java.util.Objects;

import ie.tcd.resilientcity.domain.simulation.RoadNetwork;
import ie.tcd.resilientcity.port.in.GetRoadNetworkUseCase;
import ie.tcd.resilientcity.port.out.LoadRoadNetworkPort;

/** Gets the road network from the Simulation Engine, which owns the map. */
public final class RoadNetworkProvider implements GetRoadNetworkUseCase {

    private final LoadRoadNetworkPort loadRoadNetworkPort;

    public RoadNetworkProvider(LoadRoadNetworkPort loadRoadNetworkPort) {
        this.loadRoadNetworkPort = Objects.requireNonNull(loadRoadNetworkPort, "loadRoadNetworkPort");
    }

    @Override
    public RoadNetwork getRoadNetwork() {
        return loadRoadNetworkPort.loadRoadNetwork();
    }
}
