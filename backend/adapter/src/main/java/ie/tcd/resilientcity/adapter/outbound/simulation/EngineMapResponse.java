package ie.tcd.resilientcity.adapter.outbound.simulation;

import java.util.List;

import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.Road;
import ie.tcd.resilientcity.domain.simulation.RoadNetwork;

/** The JSON answer of {@code GET /map} on the Simulation Engine. */
record EngineMapResponse(List<EngineRoad> roads) {

    record EngineRoad(List<EnginePosition> positions) {
    }

    record EnginePosition(double latitude, double longitude) {
    }

    RoadNetwork toDomain() {
        return new RoadNetwork(roads.stream()
                .map(road -> new Road(road.positions().stream()
                        .map(position -> new Position(position.latitude(), position.longitude()))
                        .toList()))
                .toList());
    }
}
