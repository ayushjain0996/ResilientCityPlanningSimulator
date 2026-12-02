package ie.tcd.resilientcity.adapter.outbound.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A row of the {@code simulation_run} table. The database gives each row its ID when it is inserted.
 */
@Entity
@Table(name = "simulation_run")
public class RunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private long seed;

    @Column(nullable = false)
    private int steps;

    @Column(name = "vehicle_count", nullable = false)
    private int vehicleCount;

    @Column(name = "vehicles_simulated", nullable = false)
    private int vehiclesSimulated;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    /**
     * Used by JPA when it loads a row.
     */
    protected RunEntity() {
    }

    /**
     * Creates a row to save. Its ID is set by the database on insert.
     *
     * @param seed the seed the run used
     * @param steps how many steps the run was asked for
     * @param vehicleCount how many vehicles the run was asked for
     * @param vehiclesSimulated how many vehicle tracks the Simulation Engine returned
     * @param completedAt when the backend received the result
     */
    public RunEntity(long seed, int steps, int vehicleCount, int vehiclesSimulated, Instant completedAt) {
        this.seed = seed;
        this.steps = steps;
        this.vehicleCount = vehicleCount;
        this.vehiclesSimulated = vehiclesSimulated;
        this.completedAt = completedAt;
    }

    /**
     * Returns the run's ID.
     *
     * @return the ID, or {@code null} before the row is saved
     */
    public Long getId() {
        return id;
    }

    /**
     * Returns the seed the run used.
     *
     * @return the seed
     */
    public long getSeed() {
        return seed;
    }

    /**
     * Returns how many steps the run was asked for.
     *
     * @return the steps
     */
    public int getSteps() {
        return steps;
    }

    /**
     * Returns how many vehicles the run was asked for.
     *
     * @return the vehicle count
     */
    public int getVehicleCount() {
        return vehicleCount;
    }

    /**
     * Returns how many vehicle tracks the Simulation Engine returned.
     *
     * @return the number of vehicles simulated
     */
    public int getVehiclesSimulated() {
        return vehiclesSimulated;
    }

    /**
     * Returns when the backend received the result.
     *
     * @return the completion time
     */
    public Instant getCompletedAt() {
        return completedAt;
    }
}
