package com.example.demo.shared;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.DatasetRepository;
import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression test: a database created before {@code OPEN_ENDED} existed stored question types in
 * an H2 ENUM column, so the app failed at startup when seeding the open-ended sample.
 */
@DataJpaTest
@Import(EnumColumnUpgrade.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED) // DDL commits; use real transactions
class EnumColumnUpgradeTest {

    @Autowired DataSource dataSource;
    @Autowired DatasetRepository datasets;
    @Autowired EnumColumnUpgrade upgrade;

    @Test
    void afterTheUpgradeEnumColumnsAcceptNamesAddedInLaterVersions() throws Exception {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        Dataset dataset = datasets.save(new Dataset("Fresh", null, "fresh.csv"));

        upgrade.upgrade();

        assertEquals(0, jdbc.queryForObject(
            "select count(*) from information_schema.columns where table_schema = 'PUBLIC' and data_type = 'ENUM'",
            Integer.class));
        // A name the current code does not know yet, as a future version would store it
        jdbc.update("insert into question (dataset_id, external_id, type, prompt) values (?, 'F1', 'A_FUTURE_TYPE', 'p')",
            dataset.getId());
        jdbc.update("delete from question where external_id = 'F1'");
        assertEquals(0, upgrade.upgrade(), "nothing left to change the second time");
        assertTrue(jdbc.queryForObject(
            "select count(*) from information_schema.table_constraints where table_schema = 'PUBLIC' and constraint_type = 'CHECK'",
            Integer.class) > 0, "other checks, such as position >= 0, are kept");
    }

    @Test
    void anOldDatabaseIsUpgradedAndAcceptsOpenEndedQuestions() throws Exception {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        Dataset old = new Dataset("Old", null, "old.csv");
        old.addQuestion(new Question("Q1", "c", QuestionType.SHORT_ANSWER, "p", "x", null, null));
        datasets.save(old);
        // Given the column as an older version of EvalStudio created it: an ENUM with three values
        upgrade.upgrade();
        jdbc.execute("alter table question alter column type set data type enum('CODE_PYTHON','MULTIPLE_CHOICE','SHORT_ANSWER')");
        assertThrows(Exception.class, () -> jdbc.update(
            "update question set type = 'OPEN_ENDED' where external_id = 'Q1'"), "the old schema rejects OPEN_ENDED");

        // When the upgrade runs
        assertEquals(1, upgrade.upgrade());

        // Then the existing row is kept and an open-ended question can be stored
        assertEquals("SHORT_ANSWER", jdbc.queryForObject(
            "select type from question where external_id = 'Q1'", String.class));
        Dataset judged = new Dataset("Open-ended", null, "open-ended.csv");
        judged.addQuestion(new Question("OE01", "c", QuestionType.OPEN_ENDED, "Explain", "ref", null, null));
        assertDoesNotThrow(() -> datasets.save(judged));
        assertEquals("OPEN_ENDED", jdbc.queryForObject(
            "select type from question where external_id = 'OE01'", String.class));
    }
}
