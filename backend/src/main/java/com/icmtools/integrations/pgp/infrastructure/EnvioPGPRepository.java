package com.icmtools.integrations.pgp.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class EnvioPGPRepository {

    private final JdbcTemplate jdbcTemplate;

    public EnvioPGPRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void registrarEnvio(
            String archivo,
            String modelo,
            String usuario,
            int registros,
            boolean enviado,
            String mensaje
    ) {

        jdbcTemplate.update(connection -> {
            var statement = connection.prepareCall(
                    """
                    CALL public.registrarenviopgp(
                        ?, ?, ?, ?, ?, ?
                    );
                    """
            );

            statement.setQueryTimeout(60 * 5);

            statement.setString(1, archivo);
            statement.setString(2, modelo);
            statement.setString(3, usuario);
            statement.setInt(4, registros);
            statement.setBoolean(5, enviado);
            statement.setString(6, mensaje);

            return statement;
        });
    }
}