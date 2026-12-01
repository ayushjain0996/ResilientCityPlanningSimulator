package ie.tcd.resilientcity.adapter.inbound.web;

import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.port.in.RunSimulationUseCase;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Runs a simulation in the Simulation Engine and returns where every vehicle went, so that the UI can show it.
 * It waits for the result, which is fine for this small simulation; the asynchronous run API replaces it.
 */
@RestController
public class SimulationController {

    private final RunSimulationUseCase runSimulationUseCase;

    public SimulationController(RunSimulationUseCase runSimulationUseCase) {
        this.runSimulationUseCase = runSimulationUseCase;
    }

    /**
     * Runs a simulation. Only a planner may run one.
     *
     * @param request the seed, the number of steps and the number of vehicles
     * @return the result of the simulation
     */
    @PostMapping("/api/simulations")
    @PreAuthorize("hasRole('PLANNER')")
    public SimulationResponse runSimulation(@RequestBody SimulationRequest request) {
        SimulationInput input = new SimulationInput(new Seed(request.seed()), request.steps(), request.vehicleCount());
        return SimulationResponse.from(runSimulationUseCase.runSimulation(input));
    }
}
