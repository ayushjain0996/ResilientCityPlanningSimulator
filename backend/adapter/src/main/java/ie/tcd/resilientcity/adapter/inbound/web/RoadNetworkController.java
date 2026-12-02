package ie.tcd.resilientcity.adapter.inbound.web;

import ie.tcd.resilientcity.port.in.GetRoadNetworkUseCase;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gives the UI the roads of the city, so that it can draw the map that vehicles move on. */
@RestController
public class RoadNetworkController {

    private final GetRoadNetworkUseCase getRoadNetworkUseCase;

    public RoadNetworkController(GetRoadNetworkUseCase getRoadNetworkUseCase) {
        this.getRoadNetworkUseCase = getRoadNetworkUseCase;
    }

    /**
     * Returns the road network. Every signed-in user with a role may look at the map.
     *
     * @return the roads, each as a line
     */
    @GetMapping("/api/road-network")
    @PreAuthorize("hasAnyRole('PLANNER', 'EMERGENCY_SERVICES_MANAGER', 'AUDITOR')")
    public RoadNetworkResponse getRoadNetwork() {
        return RoadNetworkResponse.from(getRoadNetworkUseCase.getRoadNetwork());
    }
}
