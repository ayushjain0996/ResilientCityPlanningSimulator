package ie.tcd.resilientcity.adapter.inbound.web;

import java.util.List;

import ie.tcd.resilientcity.adapter.inbound.web.SimulationResponse.PositionResponse;
import ie.tcd.resilientcity.domain.simulation.RoadNetwork;

public record RoadNetworkResponse(List<RoadResponse> roads) {

    public record RoadResponse(List<PositionResponse> positions) {
    }

    static RoadNetworkResponse from(RoadNetwork network) {
        return new RoadNetworkResponse(network.roads().stream()
                .map(road -> new RoadResponse(road.positions().stream()
                        .map(position -> new PositionResponse(position.latitude(), position.longitude()))
                        .toList()))
                .toList());
    }
}
