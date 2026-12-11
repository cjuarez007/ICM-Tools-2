package com.icmtools.shared.logs.infrastructure;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ActivityLogRepository {

    private final JdbcTemplate jdbcTemplate;

    public ActivityLogRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    public void insert(
            String user,
            String model,
            String module,
            String event,
            String description,
            String host) {

        String sql = """
                CALL public.spicmtoolsactivityloginsert(?, ?, ?, ?, ?, ?)
                """;

        jdbcTemplate.update(
                sql,
                user,
                model,
                module,
                event,
                description,
                host
        );
    }
}