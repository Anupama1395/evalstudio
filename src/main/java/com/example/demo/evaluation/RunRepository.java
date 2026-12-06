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
    // never overwrites a counter with a stale copy of the entity.

    @Modifying
    @Transactional
    @Query("update EvaluationRun r set r.status = :status, r.startedAt = :time where r.id = :id")
    int markStarted(@Param("id") Long id, @Param("status") RunStatus status, @Param("time") LocalDateTime time);

    @Modifying
    @Transactional
    @Query("""
        update EvaluationRun r set r.status = :status, r.finishedAt = :time, r.errorMessage = :error
        where r.id = :id""")
    int markFinished(@Param("id") Long id, @Param("status") RunStatus status,
                     @Param("time") LocalDateTime time, @Param("error") String error);

    @Modifying
    @Transactional
    @Query("update EvaluationRun r set r.completedTasks = r.completedTasks + 1 where r.id = :id")
    int incrementCompleted(@Param("id") Long id);
}
