package ie.tcd.resilientcity.adapter.outbound.simulation;

import java.net.http.HttpClient;
import java.time.Duration;

import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.RoadNetwork;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import ie.tcd.resilientcity.port.out.LoadRoadNetworkPort;
import ie.tcd.resilientcity.port.out.RunSimulationPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls the Python Simulation Engine over HTTP with JSON. A failure of any kind is reported as
 * {@link SimulationEngineUnavailableException}, so that technology exceptions never reach the service.
 */
@Component
public class SimulationEngineClient implements RunSimulationPort, LoadRoadNetworkPort {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(120);

    private final RestClient restClient;

    @Autowired
    public SimulationEngineClient(@Value("${resilientcity.engine.base-url}") String baseUrl) {
        this(restClient(baseUrl));
    }

    SimulationEngineClient(RestClient restClient) {
        this.restClient = restClient;
    }

    private static RestClient restClient(String baseUrl) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
    }

    @Override
    public SimulationResult runSimulation(SimulationInput input) {
        EngineSimulationRequest request = new EngineSimulationRequest(
                input.seed().value(), input.steps(), input.vehicleCount());
        EngineSimulationResponse response;
        try {
            response = restClient.post()
                    .uri("/simulate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(EngineSimulationResponse.class);
        } catch (RestClientException exception) {
            throw new SimulationEngineUnavailableException(
                    "The Simulation Engine could not run the simulation: " + exception.getMessage(), exception);
        }
        if (response == null) {
            throw new SimulationEngineUnavailableException("The Simulation Engine returned no result", null);
        }
        try {
            return response.toDomain();
        } catch (RuntimeException exception) {
            // Missing fields or values the domain rejects: the engine answered badly, the caller did nothing wrong.
            throw new SimulationEngineUnavailableException(
                    "The Simulation Engine returned an unusable result: " + exception.getMessage(), exception);
        }
    }

    @Override
    public RoadNetwork loadRoadNetwork() {
        EngineMapResponse response;
        try {
            response = restClient.get().uri("/map").retrieve().body(EngineMapResponse.class);
        } catch (RestClientException exception) {
            throw new SimulationEngineUnavailableException(
                    "The Simulation Engine could not give its map: " + exception.getMessage(), exception);
        }
        if (response == null) {
            throw new SimulationEngineUnavailableException("The Simulation Engine returned no map", null);
        }
        try {
            return response.toDomain();
        } catch (RuntimeException exception) {
            throw new SimulationEngineUnavailableException(
                    "The Simulation Engine returned an unusable map: " + exception.getMessage(), exception);
        }
    }
}
