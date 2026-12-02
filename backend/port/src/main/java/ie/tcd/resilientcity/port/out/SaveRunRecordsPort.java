package ie.tcd.resilientcity.port.out;

import ie.tcd.resilientcity.domain.RunId;
import ie.tcd.resilientcity.domain.simulation.SimulationRun;

/**
 * Saves simulation runs in Records (PostgreSQL + PostGIS) with their inputs and seeds, so that every run can be
 * looked up and repeated. Used by the Simulation Orchestrator after every run; for now that is the thin slice's
 * {@code POST /api/simulations} and the runs taken off the run queue.
 */
public interface SaveRunRecordsPort {

    /**
     * Saves the run as a new record.
     *
     * @param run the finished run, never {@code null}
     * @return the ID Records gave the run, never {@code null}
     * @throws ie.tcd.resilientcity.domain.exception.RecordsAccessException if Records cannot be written
     */
    RunId saveRunRecords(SimulationRun run);
}
