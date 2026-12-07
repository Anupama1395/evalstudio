package com.example.demo.evaluation;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import static org.junit.jupiter.api.Assertions.*;

/** Integration test of the JPA mappings and custom queries against H2. */
@DataJpaTest
class RepositoryTest {

    @Autowired TestEntityManager em;
    @Autowired RunRepository runs;
    @Autowired ModelResponseRepository responses;

    @Test
    void progressCounterLeaderboardAndReviewQueue() {
        Dataset dataset = new Dataset("D", null, "d.csv");
        Question q = new Question("Q1", "c", QuestionType.SHORT_ANSWER, "p", "x", null, null);
        dataset.addQuestion(q);
        em.persist(dataset);

        EvaluationRun run = new EvaluationRun(dataset, "run", List.of("mock"), List.of(q.getId()), false);
        em.persist(run);
        em.persist(new ModelResponse(run, q, "mock", "x", 10, null, new ScoreResult(1, 1, 1, "x", null, false), Verdict.PASS));
        em.persist(new ModelResponse(run, q, "mock", "?", 30, null, new ScoreResult(0, 0, .5, "?", null, false), Verdict.NEEDS_REVIEW));
        em.flush();

        runs.incrementCompleted(run.getId());
        assertTrue(runs.moveToRunning(run.getId(), LocalDateTime.now()));
        assertTrue(runs.finish(run.getId(), RunStatus.COMPLETED, LocalDateTime.now(), null));
        em.clear();

        EvaluationRun reloaded = runs.findById(run.getId()).orElseThrow();
        assertEquals(1, reloaded.getCompletedTasks());
        assertEquals(RunStatus.COMPLETED, reloaded.getStatus());
        assertEquals(List.of("mock"), reloaded.getModelNames());

        Object[] row = responses.leaderboardRows(Verdict.PASS, RunStatus.COMPLETED).getFirst();
        assertEquals("mock", row[0]);
        assertEquals(2L, ((Number) row[1]).longValue());
        assertEquals(1L, ((Number) row[2]).longValue());

        assertEquals(1, responses.findByVerdict(Verdict.NEEDS_REVIEW, null).size());
        assertEquals(1, responses.findByVerdict(Verdict.NEEDS_REVIEW, run.getId()).size());
        assertEquals(0, responses.findByVerdict(Verdict.NEEDS_REVIEW, run.getId() + 1).size());
    }
}
