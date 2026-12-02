package ie.tcd.resilientcity.adapter.outbound.persistence;

import ie.tcd.resilientcity.domain.RunId;
import ie.tcd.resilientcity.domain.exception.RecordsAccessException;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationRun;
import ie.tcd.resilientcity.port.out.SaveRunRecordsPort;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Stores finished simulation runs in the {@code simulation_run} table, converting {@link SimulationRun} into
 * {@link RunEntity}.
 */
@Component
public class RunPersistenceAdapter implements SaveRunRecordsPort {

    private final RunJpaRepository runJpaRepository;

    /**
     * Creates the adapter.
     *
     * @param runJpaRepository the repository for the {@code simulation_run} table
     */
    public RunPersistenceAdapter(RunJpaRepository runJpaRepository) {
        this.runJpaRepository = runJpaRepository;
    }

    @Override
    public RunId saveRunRecords(SimulationRun run) {
        SimulationInput input = run.input();
        RunEntity entity = new RunEntity(
                input.seed().value(), input.steps(), input.vehicleCount(), run.vehiclesSimulated(), run.completedAt());
        try {
            return new RunId(String.valueOf(runJpaRepository.save(entity).getId()));
        } catch (DataAccessException exception) {
            throw new RecordsAccessException("Could not save the run with seed " + input.seed().value(), exception);
        }
    }
}
