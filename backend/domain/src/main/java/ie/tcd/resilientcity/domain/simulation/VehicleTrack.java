package ie.tcd.resilientcity.domain.simulation;

import java.util.List;

/**
 * Where one vehicle was: at the start, and after each step.
 *
 * @param vehicleId identifies the vehicle within the simulation
 * @param positions the vehicle's positions in order, starting with its starting position
 */
public record VehicleTrack(int vehicleId, List<Position> positions) {

    public VehicleTrack {
        positions = List.copyOf(positions);
    }
}
