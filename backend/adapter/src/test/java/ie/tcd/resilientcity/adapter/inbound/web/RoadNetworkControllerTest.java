package ie.tcd.resilientcity.adapter.inbound.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.Road;
import ie.tcd.resilientcity.domain.simulation.RoadNetwork;
import ie.tcd.resilientcity.port.in.GetRoadNetworkUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class RoadNetworkControllerTest {

    @Mock
    private GetRoadNetworkUseCase getRoadNetworkUseCase;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new RoadNetworkController(getRoadNetworkUseCase))
                .setControllerAdvice(new SimulationExceptionHandler())
                .build();
    }

    @Test
    void returnsTheRoadsAsLinesOfPositions() throws Exception {
        when(getRoadNetworkUseCase.getRoadNetwork()).thenReturn(new RoadNetwork(List.of(
                new Road(List.of(new Position(28.6, 77.2), new Position(28.6003, 77.2005), new Position(28.6, 77.201))),
                new Road(List.of(new Position(28.6, 77.2), new Position(28.601, 77.2))))));

        mockMvc.perform(get("/api/road-network"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roads.length()").value(2))
                .andExpect(jsonPath("$.roads[0].positions.length()").value(3))
                .andExpect(jsonPath("$.roads[0].positions[1].latitude").value(28.6003))
                .andExpect(jsonPath("$.roads[0].positions[1].longitude").value(77.2005));
    }

    @Test
    void returns502ProblemDetailsWhenTheEngineIsUnavailable() throws Exception {
        when(getRoadNetworkUseCase.getRoadNetwork())
                .thenThrow(new SimulationEngineUnavailableException("Connection refused", null));

        mockMvc.perform(get("/api/road-network"))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
