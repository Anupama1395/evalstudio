package com.example.demo.shared;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Keeps enum columns able to accept enum constants added in later versions.
 *
 * <p>Hibernate 7 writes the list of allowed enum names into the schema: as an H2 {@code ENUM}
 * column type (older versions of EvalStudio) or as a {@code CHECK (col IN (...))} constraint.
 * {@code ddl-auto=update} never changes an existing column or constraint, so a constant added later
 * (such as {@code QuestionType.OPEN_ENDED}) was rejected by an existing database and startup
 * failed while seeding the open-ended sample.
 *
 * <p>This runner turns {@code ENUM} columns into {@code VARCHAR} (keeping the stored values) and
 * drops the {@code IN (...)} checks, so the database stores enum names as plain text and Java
 * decides which names are valid. It runs before every other startup runner and does nothing on a
 * database that is already up to date. Other checks (such as {@code position >= 0}) are kept.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class EnumColumnUpgrade implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EnumColumnUpgrade.class);

    /** Wide enough for every enum constant in the application (the entities use length 20). */
    static final int VARCHAR_LENGTH = 20;

    /** A check that only lists allowed values for one column, as H2 stores it: "TYPE" IN('A', 'B'). */
    private static final Pattern VALUE_LIST_CHECK = Pattern.compile("^\\(*\"?\\w+\"?\\s+IN\\s*\\(\\s*'.*");

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    public EnumColumnUpgrade(DataSource dataSource) {
        this.dataSource = dataSource;
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        upgrade();
    }

    /** Applies the upgrade; returns the number of schema changes made (0 when already up to date). */
    public int upgrade() throws SQLException {
        if (!isH2()) return 0;
        return dropValueListChecks() + convertEnumColumns();
    }

    private int dropValueListChecks() {
        List<String[]> checks = jdbc.query("""
                select tc.table_name, tc.constraint_name, cc.check_clause
                from information_schema.table_constraints tc
                join information_schema.check_constraints cc
                  on cc.constraint_schema = tc.constraint_schema and cc.constraint_name = tc.constraint_name
                where tc.table_schema = 'PUBLIC' and tc.constraint_type = 'CHECK'
                order by tc.table_name, tc.constraint_name""",
            (rs, row) -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)});
        int dropped = 0;
        for (String[] check : checks) {
            if (!VALUE_LIST_CHECK.matcher(check[2].strip()).matches()) continue;
            jdbc.execute("alter table " + quote(check[0]) + " drop constraint " + quote(check[1]));
            log.info("Dropped value-list check on {}: {}", check[0], check[2]);
            dropped++;
        }
        return dropped;
    }

    private int convertEnumColumns() {
        List<String[]> columns = jdbc.query("""
                select table_name, column_name from information_schema.columns
                where table_schema = 'PUBLIC' and data_type = 'ENUM'
                order by table_name, column_name""",
            (rs, row) -> new String[] {rs.getString(1), rs.getString(2)});
        for (String[] column : columns) {
            jdbc.execute("alter table " + quote(column[0]) + " alter column " + quote(column[1])
                + " set data type varchar(" + VARCHAR_LENGTH + ")");
            log.info("Upgraded column {}.{} from ENUM to VARCHAR({})", column[0], column[1], VARCHAR_LENGTH);
        }
        return columns.size();
    }

    private boolean isH2() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            return "H2".equals(connection.getMetaData().getDatabaseProductName());
        }
    }

    /** Names come from the database's own catalog; quoting keeps them exact. */
    private static String quote(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }
}
