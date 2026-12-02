package ie.tcd.resilientcity.adapter.inbound.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.exception.RecordsAccessException;
import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.domain.simulation.VehicleTrack;
import ie.tcd.resilientcity.port.in.RunSimulationUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class SimulationControllerTest {

    @Mock
    private RunSimulationUseCase runSimulationUseCase;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new SimulationController(runSimulationUseCase))
                .setControllerAdvice(new SimulationExceptionHandler())
                .build();
    }

    private static String body(long seed, int steps, int vehicleCount) {
        return "{\"seed\":" + seed + ",\"steps\":" + steps + ",\"vehicleCount\":" + vehicleCount + "}";
    }

    @Test
    void returnsTheSimulationResultAsJson() throws Exception {
        SimulationResult result = new SimulationResult(
                new Seed(15),
                1,
                List.of(new VehicleTrack(1, List.of(new Position(28.6, 77.2), new Position(28.601, 77.2)))));
        when(runSimulationUseCase.runSimulation(any())).thenReturn(result);

        mockMvc.perform(post("/api/simulations").contentType(MediaType.APPLICATION_JSON).content(body(15, 1, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seed").value(15))
                .andExpect(jsonPath("$.steps").value(1))
                .andExpect(jsonPath("$.vehicleCount").value(1))
                .andExpect(jsonPath("$.vehicles[0].vehicleId").value(1))
                .andExpect(jsonPath("$.vehicles[0].positions[1].latitude").value(28.601))
                .andExpect(jsonPath("$.vehicles[0].positions[1].longitude").value(77.2));
        verify(runSimulationUseCase).runSimulation(new SimulationInput(new Seed(15), 1, 1));
    }

    @Test
    void returns400ProblemDetailsForAnInputOutOfRange() throws Exception {
        mockMvc.perform(post("/api/simulations").contentType(MediaType.APPLICATION_JSON).content(body(15, 0, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("steps")));
    }

    @Test
    void returns400ProblemDetailsForANegativeSeed() throws Exception {
        mockMvc.perform(post("/api/simulations").contentType(MediaType.APPLICATION_JSON).content(body(-1, 5, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("seed")));
    }

    @Test
    void returns502ProblemDetailsWhenTheEngineIsUnavailable() throws Exception {
        when(runSimulationUseCase.runSimulation(any()))
                .thenThrow(new SimulationEngineUnavailableException("Connection refused", null));

        mockMvc.perform(post("/api/simulations").contentType(MediaType.APPLICATION_JSON).content(body(15, 5, 1)))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Connection refused"))));
    }

    @Test
    void returns503ProblemDetailsWhenTheRunCannotBeSaved() throws Exception {
        when(runSimulationUseCase.runSimulation(any()))
                .thenThrow(new RecordsAccessException("Could not save the run with seed 15", null));

        mockMvc.perform(post("/api/simulations").contentType(MediaType.APPLICATION_JSON).content(body(15, 5, 1)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("could not be saved")));
    }
}
