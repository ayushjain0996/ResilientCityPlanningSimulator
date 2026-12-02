package ie.tcd.resilientcity.adapter.outbound.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;

import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import ie.tcd.resilientcity.domain.simulation.Position;
import ie.tcd.resilientcity.domain.simulation.RoadNetwork;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SimulationEngineClientTest {

    private static final SimulationInput INPUT = new SimulationInput(new Seed(15), 2, 1);

    private static final String ENGINE_ANSWER = """
            {"seed":15,"steps":2,"vehicleCount":1,"vehicles":[{"vehicleId":1,"positions":[
            {"latitude":28.6,"longitude":77.2},{"latitude":28.601,"longitude":77.2},
            {"latitude":28.601,"longitude":77.201}]}]}""";

    private MockRestServiceServer engine;
    private SimulationEngineClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://engine.test");
        engine = MockRestServiceServer.bindTo(builder).build();
        client = new SimulationEngineClient(builder.build());
    }

    @Test
    void postsTheSeedStepsAndVehicleCountAsJson() {
        engine.expect(requestTo("http://engine.test/simulate"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string("{\"seed\":15,\"steps\":2,\"vehicleCount\":1}"))
                .andRespond(withSuccess(ENGINE_ANSWER, MediaType.APPLICATION_JSON));

        client.runSimulation(INPUT);

        engine.verify();
    }

    @Test
    void turnsTheEnginesAnswerIntoADomainResult() {
        engine.expect(requestTo("http://engine.test/simulate"))
                .andRespond(withSuccess(ENGINE_ANSWER, MediaType.APPLICATION_JSON));

        SimulationResult result = client.runSimulation(INPUT);

        assertThat(result.seed()).isEqualTo(new Seed(15));
        assertThat(result.steps()).isEqualTo(2);
        assertThat(result.vehicles()).hasSize(1);
        assertThat(result.vehicles().get(0).vehicleId()).isEqualTo(1);
        assertThat(result.vehicles().get(0).positions()).containsExactly(
                new Position(28.6, 77.2), new Position(28.601, 77.2), new Position(28.601, 77.201));
    }

    @Test
    void reportsAnEngineErrorAsUnavailable() {
        engine.expect(requestTo("http://engine.test/simulate")).andRespond(withServerError());

        assertThatThrownBy(() -> client.runSimulation(INPUT))
                .isInstanceOf(SimulationEngineUnavailableException.class)
                .hasCauseInstanceOf(org.springframework.web.client.RestClientException.class);
    }

    @Test
    void reportsAnUnreachableEngineAsUnavailable() {
        engine.expect(requestTo("http://engine.test/simulate")).andRespond(request -> {
            throw new IOException("Connection refused");
        });

        assertThatThrownBy(() -> client.runSimulation(INPUT))
                .isInstanceOf(SimulationEngineUnavailableException.class);
    }

    @Test
    void reportsAnAnswerWithoutVehiclesAsUnavailable() {
        engine.expect(requestTo("http://engine.test/simulate")).andRespond(
                withSuccess("{\"seed\":15,\"steps\":2,\"vehicleCount\":1}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.runSimulation(INPUT))
                .isInstanceOf(SimulationEngineUnavailableException.class);
    }

    @Test
    void reportsAnAnswerWithANegativeSeedAsUnavailable() {
        engine.expect(requestTo("http://engine.test/simulate")).andRespond(
                withSuccess(ENGINE_ANSWER.replace("\"seed\":15", "\"seed\":-1"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.runSimulation(INPUT))
                .isInstanceOf(SimulationEngineUnavailableException.class);
    }

    @Test
    void reportsAMapWithoutRoadsAsUnavailable() {
        engine.expect(requestTo("http://engine.test/map"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.loadRoadNetwork())
                .isInstanceOf(SimulationEngineUnavailableException.class);
    }

    private static final String MAP_ANSWER = """
            {"roads":[
            {"positions":[{"latitude":28.6,"longitude":77.2},{"latitude":28.6003,"longitude":77.2005},
            {"latitude":28.6,"longitude":77.201}]},
            {"positions":[{"latitude":28.6,"longitude":77.2},{"latitude":28.601,"longitude":77.2}]}]}""";

    @Test
    void getsTheRoadNetworkFromTheEnginesMapEndpoint() {
        engine.expect(requestTo("http://engine.test/map"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(MAP_ANSWER, MediaType.APPLICATION_JSON));

        RoadNetwork network = client.loadRoadNetwork();

        engine.verify();
        assertThat(network.roads()).hasSize(2);
        assertThat(network.roads().get(0).positions()).containsExactly(
                new Position(28.6, 77.2), new Position(28.6003, 77.2005), new Position(28.6, 77.201));
        assertThat(network.roads().get(1).positions()).hasSize(2);
    }

    @Test
    void reportsAMissingMapAsUnavailable() {
        engine.expect(requestTo("http://engine.test/map")).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.loadRoadNetwork())
                .isInstanceOf(SimulationEngineUnavailableException.class);
    }
}
