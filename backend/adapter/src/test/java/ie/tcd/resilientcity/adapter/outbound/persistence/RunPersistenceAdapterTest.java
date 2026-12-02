package ie.tcd.resilientcity.adapter.outbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ie.tcd.resilientcity.domain.RunId;
import ie.tcd.resilientcity.domain.Seed;
import ie.tcd.resilientcity.domain.exception.RecordsAccessException;
import ie.tcd.resilientcity.domain.simulation.SimulationInput;
import ie.tcd.resilientcity.domain.simulation.SimulationRun;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RunPersistenceAdapterTest {

    private static final Instant COMPLETED_AT = Instant.parse("2026-12-02T10:15:30Z");
    private static final SimulationRun RUN =
            new SimulationRun(new SimulationInput(new Seed(15), 20, 10), 9, COMPLETED_AT);

    @Mock
    private RunJpaRepository runJpaRepository;

    @Test
    void savesTheRunsInputsSeedAndSummaryAndReturnsTheIdTheDatabaseGaveIt() {
        when(runJpaRepository.save(any())).thenAnswer(invocation -> {
            RunEntity entity = invocation.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 42L);
            return entity;
        });
        RunPersistenceAdapter adapter = new RunPersistenceAdapter(runJpaRepository);

        RunId runId = adapter.saveRunRecords(RUN);

        ArgumentCaptor<RunEntity> saved = ArgumentCaptor.forClass(RunEntity.class);
        verify(runJpaRepository).save(saved.capture());
        assertThat(saved.getValue().getSeed()).isEqualTo(15);
        assertThat(saved.getValue().getSteps()).isEqualTo(20);
        assertThat(saved.getValue().getVehicleCount()).isEqualTo(10);
        assertThat(saved.getValue().getVehiclesSimulated()).isEqualTo(9);
        assertThat(saved.getValue().getCompletedAt()).isEqualTo(COMPLETED_AT);
        assertThat(runId).isEqualTo(new RunId("42"));
    }

    @Test
    void wrapsDatabaseFailuresInRecordsAccessException() {
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("database is down");
        when(runJpaRepository.save(any())).thenThrow(failure);
        RunPersistenceAdapter adapter = new RunPersistenceAdapter(runJpaRepository);

        assertThatThrownBy(() -> adapter.saveRunRecords(RUN))
                .isInstanceOf(RecordsAccessException.class)
                .hasMessageContaining("15")
                .hasCause(failure);
    }
}
