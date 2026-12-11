package com.icmtools.integrations.pgp.infrastructure;


import com.icmtools.integrations.pgp.application.dto.QueryResultDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Repository;

import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.List;

@Repository
public class QueryRepository {

    private final JdbcTemplate jdbcTemplate;

    public QueryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public QueryResultDto execute(String sql) {

        return jdbcTemplate.query(
                connection -> {
                    var statement = connection.prepareStatement(sql);
                    statement.setQueryTimeout(60 * 30);
                    return statement;
                },
                (ResultSetExtractor<QueryResultDto>) rs -> {

                    ResultSetMetaData metadata = rs.getMetaData();
                    int columnCount = metadata.getColumnCount();

                    List<String> headers = new ArrayList<>();

                    for (int i = 1; i <= columnCount; i++) {
                        headers.add(metadata.getColumnLabel(i));
                    }

                    List<List<String>> rows = new ArrayList<>();

                    while (rs.next()) {
                        List<String> row = new ArrayList<>();

                        for (int i = 1; i <= columnCount; i++) {
                            Object value = rs.getObject(i);
                            row.add(value != null ? value.toString() : null);
                        }

                        rows.add(row);
                    }

                    return new QueryResultDto(headers, rows);
                }
        );
    }
}