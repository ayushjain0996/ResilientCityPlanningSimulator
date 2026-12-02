package ie.tcd.resilientcity.domain.simulation;

import java.util.Objects;

import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.exception.InvalidSimulationInputException;

/**
 * What a simulation is asked to do.
 *
 * @param seed fixes the simulation's randomness, so the same seed gives the same result; at most
 *         {@link #MAX_SEED}, the largest whole number a browser can hold exactly
 * @param steps how many steps to run, from 1 to {@link #MAX_STEPS}
 * @param vehicleCount how many vehicles to simulate, from 1 to {@link #MAX_VEHICLES}
 */
public record SimulationInput(Seed seed, int steps, int vehicleCount) {

    public static final long MAX_SEED = 9_007_199_254_740_991L;
    public static final int MAX_STEPS = 200;
    public static final int MAX_VEHICLES = 100;

    /**
     * Creates the input.
     *
     * @throws NullPointerException if {@code seed} is {@code null}
     * @throws InvalidSimulationInputException if the seed, the steps or the vehicle count is out of range
     */
    public SimulationInput {
        Objects.requireNonNull(seed, "seed");
        if (seed.value() > MAX_SEED) {
            throw new InvalidSimulationInputException("The seed must be at most " + MAX_SEED + ", but was " + seed.value());
        }
        if (steps < 1 || steps > MAX_STEPS) {
            throw new InvalidSimulationInputException("The steps must be from 1 to " + MAX_STEPS + ", but were " + steps);
        }
        if (vehicleCount < 1 || vehicleCount > MAX_VEHICLES) {
            throw new InvalidSimulationInputException(
                    "The vehicle count must be from 1 to " + MAX_VEHICLES + ", but was " + vehicleCount);
        }
    }
}
