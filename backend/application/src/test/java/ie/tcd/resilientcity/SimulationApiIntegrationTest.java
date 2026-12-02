package ie.tcd.resilientcity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.Road;
import ie.tcd.resilientcity.domain.simulation.RoadNetwork;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.domain.simulation.VehicleTrack;
import ie.tcd.resilientcity.port.out.LoadRoadNetworkPort;
import ie.tcd.resilientcity.port.out.RunSimulationPort;
import ie.tcd.resilientcity.port.out.SaveRunRecordsPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** The whole web, security and service stack with only the Simulation Engine replaced by a mock. */
@SpringBootTest(properties = "FIREBASE_PROJECT_ID=test-project")
@Import(PostgisTestcontainersConfig.class)
class SimulationApiIntegrationTest {

    private static final String BODY = "{\"seed\":15,\"steps\":1,\"vehicleCount\":1}";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @MockitoBean
    private RunSimulationPort runSimulationPort;

    @MockitoBean
    private LoadRoadNetworkPort loadRoadNetworkPort;

    @MockitoSpyBean
    private SaveRunRecordsPort saveRunRecordsPort;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private JwtRequestPostProcessor tokenWithRole(String role) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("uid-1")
                .claim("role", role)
                .build();
        return jwt().jwt(jwt).authorities(jwtAuthenticationConverter.convert(jwt).getAuthorities());
    }

    @Test
    void theMapNeedsAToken() throws Exception {
        mockMvc.perform(get("/api/road-network")).andExpect(status().isUnauthorized());

        verify(loadRoadNetworkPort, never()).loadRoadNetwork();
    }

    @Test
    void aUserWithoutARoleMayNotSeeTheMap() throws Exception {
        mockMvc.perform(get("/api/road-network").with(tokenWithRole(null))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PLANNER", "EMERGENCY_SERVICES_MANAGER", "AUDITOR"})
    void everyRoleMaySeeTheMap(String role) throws Exception {
        when(loadRoadNetworkPort.loadRoadNetwork()).thenReturn(new RoadNetwork(
                List.of(new Road(List.of(new Position(28.6, 77.2), new Position(28.601, 77.2))))));

        mockMvc.perform(get("/api/road-network").with(tokenWithRole(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roads.length()").value(1))
                .andExpect(jsonPath("$.roads[0].positions.length()").value(2));
    }

    @Test
    void aSimulationNeedsAToken() throws Exception {
        mockMvc.perform(post("/api/simulations").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());

        verify(runSimulationPort, never()).runSimulation(any());
    }

    @Test
    void anAuditorMayNotRunASimulation() throws Exception {
        mockMvc.perform(post("/api/simulations").with(tokenWithRole("AUDITOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());

        verify(runSimulationPort, never()).runSimulation(any());
        verify(saveRunRecordsPort, never()).saveRunRecords(any());
    }

    @Test
    void anEmergencyServicesManagerMayNotRunASimulation() throws Exception {
        mockMvc.perform(post("/api/simulations").with(tokenWithRole("EMERGENCY_SERVICES_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void aPlannerGetsTheResultTheEngineProduced() throws Exception {
        when(runSimulationPort.runSimulation(any())).thenReturn(new SimulationResult(
                new Seed(15),
                1,
                List.of(new VehicleTrack(1, List.of(new Position(28.6, 77.2), new Position(28.601, 77.2))))));

        mockMvc.perform(post("/api/simulations").with(tokenWithRole("PLANNER"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seed").value(15))
                .andExpect(jsonPath("$.vehicleCount").value(1))
                .andExpect(jsonPath("$.vehicles[0].positions.length()").value(2));
        verify(saveRunRecordsPort).saveRunRecords(argThat(run ->
                run.input().equals(new SimulationInput(new Seed(15), 1, 1)) && run.vehiclesSimulated() == 1));
    }
}
