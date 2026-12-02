package ie.tcd.resilientcity.adapter.outbound.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for the {@code simulation_run} table.
 */
public interface RunJpaRepository extends JpaRepository<RunEntity, Long> {
}
