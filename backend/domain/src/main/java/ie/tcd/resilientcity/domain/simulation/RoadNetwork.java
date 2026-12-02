package ie.tcd.resilientcity.domain.simulation;

import java.util.List;

/**
 * The roads of the city that the simulation runs on.
 *
 * @param roads every road once, so that a two-way street is one line
 */
public record RoadNetwork(List<Road> roads) {

    public RoadNetwork {
        roads = List.copyOf(roads);
    }
}
