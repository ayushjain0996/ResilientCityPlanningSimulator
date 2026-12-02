package ie.tcd.resilientcity.domain.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.exception.InvalidSimulationInputException;
import org.junit.jupiter.api.Test;

class SimulationInputTest {

    private static final Seed SEED = new Seed(15);

    @Test
    void acceptsTheSmallestAndLargestAllowedValues() {
        assertThat(new SimulationInput(new Seed(0), 1, 1)).isNotNull();
        assertThat(new SimulationInput(
                new Seed(SimulationInput.MAX_SEED), SimulationInput.MAX_STEPS, SimulationInput.MAX_VEHICLES))
                .isNotNull();
    }

    @Test
    void rejectsZeroSteps() {
        assertThatThrownBy(() -> new SimulationInput(SEED, 0, 5))
                .isInstanceOf(InvalidSimulationInputException.class)
                .hasMessageContaining("steps");
    }

    @Test
    void rejectsMoreStepsThanTheMaximum() {
        assertThatThrownBy(() -> new SimulationInput(SEED, SimulationInput.MAX_STEPS + 1, 5))
                .isInstanceOf(InvalidSimulationInputException.class);
    }

    @Test
    void rejectsZeroVehicles() {
        assertThatThrownBy(() -> new SimulationInput(SEED, 5, 0))
                .isInstanceOf(InvalidSimulationInputException.class)
                .hasMessageContaining("vehicle count");
    }

    @Test
    void rejectsMoreVehiclesThanTheMaximum() {
        assertThatThrownBy(() -> new SimulationInput(SEED, 5, SimulationInput.MAX_VEHICLES + 1))
                .isInstanceOf(InvalidSimulationInputException.class);
    }

    @Test
    void rejectsASeedThatABrowserCannotHoldExactly() {
        assertThatThrownBy(() -> new SimulationInput(new Seed(SimulationInput.MAX_SEED + 1), 5, 5))
                .isInstanceOf(InvalidSimulationInputException.class)
                .hasMessageContaining("seed");
    }

    @Test
    void rejectsAMissingSeed() {
        assertThatThrownBy(() -> new SimulationInput(null, 5, 5)).isInstanceOf(NullPointerException.class);
    }
}
