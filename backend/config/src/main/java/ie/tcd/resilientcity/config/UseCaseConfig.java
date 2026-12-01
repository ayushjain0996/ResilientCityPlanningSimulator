package ie.tcd.resilientcity.config;

import ie.tcd.resilientcity.port.in.ExecuteRunUseCase;
import ie.tcd.resilientcity.port.in.GetRoadNetworkUseCase;
import ie.tcd.resilientcity.port.in.HealthCheckUseCase;
import ie.tcd.resilientcity.port.in.RunSimulationUseCase;
import ie.tcd.resilientcity.port.out.LoadRoadNetworkPort;
import ie.tcd.resilientcity.port.out.RunSimulationPort;
import ie.tcd.resilientcity.service.health.HealthChecker;
import ie.tcd.resilientcity.service.orchestration.RoadNetworkProvider;
import ie.tcd.resilientcity.service.orchestration.RunExecutor;
import ie.tcd.resilientcity.service.orchestration.SimulationOrchestrator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UseCaseConfig {

    @Bean
    public HealthCheckUseCase healthCheckUseCase() {
        return new HealthChecker();
    }

    @Bean
    public RunSimulationUseCase runSimulationUseCase(RunSimulationPort runSimulationPort) {
        return new SimulationOrchestrator(runSimulationPort);
    }

    @Bean
    public GetRoadNetworkUseCase getRoadNetworkUseCase(LoadRoadNetworkPort loadRoadNetworkPort) {
        return new RoadNetworkProvider(loadRoadNetworkPort);
    }

    @Bean
    public ExecuteRunUseCase executeRunUseCase(RunSimulationUseCase runSimulationUseCase) {
        return new RunExecutor(runSimulationUseCase);
    }
}
