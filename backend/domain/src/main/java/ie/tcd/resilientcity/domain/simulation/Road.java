package ie.tcd.resilientcity.domain.simulation;

import java.util.List;

/**
 * One road, drawn as a line.
 *
 * @param positions the points of the line in order; a road that bends has more than two
 */
public record Road(List<Position> positions) {

    public Road {
        positions = List.copyOf(positions);
    }
}
