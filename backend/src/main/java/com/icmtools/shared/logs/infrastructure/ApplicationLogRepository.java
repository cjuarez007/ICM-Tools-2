package com.icmtools.shared.logs.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ApplicationLogRepository {

    private final JdbcTemplate jdbcTemplate;

    public ApplicationLogRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(
            String moduleName,
            String event,
            String type,
            String description) {

        String sql = """
                CALL public."spICMToolsApplicationLogInsert"(?, ?, ?, ?)
                """;

        jdbcTemplate.update(
                sql,
                moduleName,
                event,
                type,
                description
        );
    }
}