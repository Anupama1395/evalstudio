package com.example.demo.evaluation;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface RunRepository extends JpaRepository<EvaluationRun, Long> {

    List<EvaluationRun> findAllByOrderByCreatedAtDescIdDesc();

    List<EvaluationRun> findTop8ByOrderByCreatedAtDescIdDesc();

    List<EvaluationRun> findByStatusOrderByCreatedAtDescIdDesc(RunStatus status);

    List<EvaluationRun> findByStatusIn(List<RunStatus> statuses);

    // Status and progress are changed with UPDATE statements so the background runner
    // never overwrites a counter with a stale copy of the entity. Status updates are guarded
    // ("and r.status in :from"), so only transitions that RunStatus allows can happen (State pattern).

    @Modifying
    @Transactional
    @Query("""
        update EvaluationRun r set r.status = :status, r.startedAt = :time
        where r.id = :id and r.status in :from""")
    int markStarted(@Param("id") Long id, @Param("status") RunStatus status, @Param("time") LocalDateTime time,
                    @Param("from") List<RunStatus> from);

    @Modifying
    @Transactional
    @Query("""
        update EvaluationRun r set r.status = :status, r.finishedAt = :time, r.errorMessage = :error
        where r.id = :id and r.status in :from""")
    int markFinished(@Param("id") Long id, @Param("status") RunStatus status,
                     @Param("time") LocalDateTime time, @Param("error") String error,
                     @Param("from") List<RunStatus> from);

    /** QUEUED to RUNNING. False if the run is no longer queued (for example cancelled meanwhile). */
    default boolean moveToRunning(Long id, LocalDateTime time) {
        return markStarted(id, RunStatus.RUNNING, time, RunStatus.statesThatCanMoveTo(RunStatus.RUNNING)) == 1;
    }

    /** Moves the run to a finished state. False if the current state does not allow it. */
    default boolean finish(Long id, RunStatus status, LocalDateTime time, String error) {
        return markFinished(id, status, time, error, RunStatus.statesThatCanMoveTo(status)) == 1;
    }

    @Modifying
    @Transactional
    @Query("update EvaluationRun r set r.completedTasks = r.completedTasks + 1 where r.id = :id")
    int incrementCompleted(@Param("id") Long id);
}
