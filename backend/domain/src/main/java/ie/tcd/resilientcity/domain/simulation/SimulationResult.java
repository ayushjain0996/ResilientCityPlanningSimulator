package ie.tcd.resilientcity.domain.simulation;

import java.util.List;

import ie.tcd.resilientcity.domain.Seed;

/**
 * What a simulation produced.
 *
 * @param seed the seed the simulation ran with, kept so that the run can be repeated exactly
 * @param steps how many steps were run
 * @param vehicles the track of every vehicle
 */
public record SimulationResult(Seed seed, int steps, List<VehicleTrack> vehicles) {

    public SimulationResult {
        vehicles = List.copyOf(vehicles);
    }
}
