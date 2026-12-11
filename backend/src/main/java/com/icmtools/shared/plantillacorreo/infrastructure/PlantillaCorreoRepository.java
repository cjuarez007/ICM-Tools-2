package com.icmtools.shared.plantillacorreo.infrastructure;

import com.icmtools.shared.plantillacorreo.domain.entities.PlantillaCorreo;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class PlantillaCorreoRepository {

    private final JdbcTemplate jdbcTemplate;

    public PlantillaCorreoRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<PlantillaCorreo> findById(int id) {

        String sql = """
                SELECT
                    "Destinatarios" AS destinatarios,
                    "CC" AS cc,
                    "Asunto" AS asunto,
                    "Mensaje" AS mensaje
                FROM public."PlantillaCorreoTest"(?)
                """;

        return jdbcTemplate.query(
                sql,
                new DataClassRowMapper<>(PlantillaCorreo.class),
                id
        ).stream().findFirst();
    }
}