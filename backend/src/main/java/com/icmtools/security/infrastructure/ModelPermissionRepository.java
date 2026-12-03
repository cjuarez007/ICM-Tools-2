package com.icmtools.security.infrastructure;

import com.icmtools.security.application.dto.ModelPermissionDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ModelPermissionRepository {

    private final JdbcTemplate jdbcTemplate;

    public ModelPermissionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ModelPermissionDto> findByEmail(String email) {

        String sql = """
                SELECT *
                FROM public."GetModelsByEmail"(?)
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new ModelPermissionDto(
                        rs.getString("IDModel"),
                        rs.getString("Model"),
                        rs.getString("ModelDescription")
                ),
                email
        );
    }
}