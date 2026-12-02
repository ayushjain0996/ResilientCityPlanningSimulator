package ie.tcd.resilientcity.adapter.inbound.web;

import java.util.List;

import ie.tcd.resilientcity.domain.simulation.SimulationResult;

public record SimulationResponse(long seed, int steps, int vehicleCount, List<VehicleResponse> vehicles) {

    public record VehicleResponse(int vehicleId, List<PositionResponse> positions) {
    }

    public record PositionResponse(double latitude, double longitude) {
    }

    static SimulationResponse from(SimulationResult result) {
        List<VehicleResponse> vehicles = result.vehicles().stream()
                .map(track -> new VehicleResponse(
                        track.vehicleId(),
                        track.positions().stream()
                                .map(position -> new PositionResponse(position.latitude(), position.longitude()))
                                .toList()))
                .toList();
        return new SimulationResponse(result.seed().value(), result.steps(), vehicles.size(), vehicles);
    }
}
