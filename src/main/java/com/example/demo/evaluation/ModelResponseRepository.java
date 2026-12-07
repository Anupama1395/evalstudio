package com.example.demo.evaluation;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ModelResponseRepository extends JpaRepository<ModelResponse, Long> {

    @Query("""
        select r from ModelResponse r join fetch r.question q
        where r.run.id = :runId
        order by q.id, r.modelName""")
    List<ModelResponse> findForRun(@Param("runId") Long runId);

    @Query("""
        select r from ModelResponse r join fetch r.question join fetch r.run
        where r.id = :id""")
    Optional<ModelResponse> findDetailed(@Param("id") Long id);

    @Query("""
        select r from ModelResponse r join fetch r.question join fetch r.run run
        where r.finalVerdict = :verdict and (:runId is null or run.id = :runId)
        order by run.id desc, r.id""")
    List<ModelResponse> findByVerdict(@Param("verdict") Verdict verdict, @Param("runId") Long runId);

    /** Answers of the given models in runs with the given status, optionally limited to one run. */
    @Query("""
        select r from ModelResponse r join fetch r.question join fetch r.run run
        where run.status = :status and r.modelName in :models and (:runId is null or run.id = :runId)
        order by r.id""")
    List<ModelResponse> findForModels(@Param("models") List<String> models, @Param("status") RunStatus status,
                                      @Param("runId") Long runId);

    long countByFinalVerdict(Verdict verdict);

    /** model, responses, passed, average score, average latency over completed runs. */
    @Query("""
        select r.modelName, count(r),
               sum(case when r.finalVerdict = :pass then 1 else 0 end),
               avg(r.overallScore), avg(r.latencyMs)
        from ModelResponse r
        where r.run.status = :status
        group by r.modelName""")
    List<Object[]> leaderboardRows(@Param("pass") Verdict pass, @Param("status") RunStatus status);
}
