package com.icmtools.security.infrastructure;

import com.icmtools.security.application.dto.ModelPermissionDto;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ModelPermissionRepository {

    private final JdbcTemplate jdbcTemplate;

    public ModelPermissionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ModelPermissionDto> ModelPermission(String user) {

        String sql = """
            SELECT
                "IDModel" AS "idModel",
                "Model" AS "model",
                "ModelDescription" AS "modelDescription"
            FROM public."GetModelsByEmail"(?)
            """;

        return jdbcTemplate.query(
                sql,
                new BeanPropertyRowMapper<>(ModelPermissionDto.class),
                user
        );
    }
}