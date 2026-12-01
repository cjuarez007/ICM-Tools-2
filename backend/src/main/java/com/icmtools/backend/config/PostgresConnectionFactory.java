package com.icmtools.backend.config;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Component;

/**
 * Crea conexiones PostgreSQL a partir de la configuracion de la aplicacion.
 */
@Component
@Lazy
public class PostgresConnectionFactory {

    private final String url;
    private final String username;
    private final String password;

    public PostgresConnectionFactory(@Value("${PGSQL_CONNECTION}") String url,
            @Value("${PGSQL_USERNAME}") String username,
            @Value("${PGSQL_PASSWORD}") String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    public DataSource createDataSource() {
        return new DriverManagerDataSource(url, username, password);
    }
}
