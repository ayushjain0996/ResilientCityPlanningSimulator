package ie.tcd.resilientcity.adapter.outbound.simulation;

import java.util.List;

import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.domain.simulation.VehicleTrack;

/** The JSON answer of {@code POST /simulate} on the Simulation Engine. */
record EngineSimulationResponse(long seed, int steps, int vehicleCount, List<Vehicle> vehicles) {

    record Vehicle(int vehicleId, List<EnginePosition> positions) {
    }

    record EnginePosition(double latitude, double longitude) {
    }

    SimulationResult toDomain() {
        List<VehicleTrack> tracks = vehicles.stream()
                .map(vehicle -> new VehicleTrack(
                        vehicle.vehicleId(),
                        vehicle.positions().stream()
                                .map(position -> new Position(position.latitude(), position.longitude()))
                                .toList()))
                .toList();
        return new SimulationResult(new Seed(seed), steps, tracks);
    }
}
