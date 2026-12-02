package ie.tcd.resilientcity.domain.simulation;

import java.time.Instant;
import java.util.Objects;

/**
 * A simulation that has finished, as it is saved in Records: what it was asked to do, with its seed so that it can
 * be repeated exactly, and a summary of what it produced.
 *
 * @param input what the simulation was asked to do, including its seed
 * @param vehiclesSimulated how many vehicle tracks the Simulation Engine returned
 * @param completedAt when the backend received the result, from the server's clock
 */
public record SimulationRun(SimulationInput input, int vehiclesSimulated, Instant completedAt) {

    /**
     * Creates the run.
     *
     * @throws NullPointerException if {@code input} or {@code completedAt} is {@code null}
     */
    public SimulationRun {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(completedAt, "completedAt");
    }
}
