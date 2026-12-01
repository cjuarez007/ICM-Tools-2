package com.icmtools.backend.config;

import javax.sql.DataSource;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Conexiones directas equivalentes a las del legado: PostgreSQL (PGSQL_CONNECTION)
 * para las funciones de validacion y la base ICM origen de los catalogos.
 */
@Configuration
@EnableConfigurationProperties(IcmToolsProperties.class)
public class DataSourcesConfig {

    @Bean(name = "pgsqlJdbcTemplate")
    public JdbcTemplate pgsqlJdbcTemplate(IcmToolsProperties props) {
        return new JdbcTemplate(buildDataSource(props.getPgsql()));
    }

    @Bean(name = "icmJdbcTemplate")
    public JdbcTemplate icmJdbcTemplate(IcmToolsProperties props) {
        IcmToolsProperties.Datasource icm = props.getIcm();
        if (!icm.isConfigured()) {
            return null;
        }
        return new JdbcTemplate(buildDataSource(icm));
    }

    private DataSource buildDataSource(IcmToolsProperties.Datasource cfg) {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setUrl(cfg.getUrl());
        ds.setUsername(cfg.getUsername());
        ds.setPassword(cfg.getPassword());
        if (cfg.getDriverClassName() != null && !cfg.getDriverClassName().isBlank()) {
            ds.setDriverClassName(cfg.getDriverClassName());
        }
        return ds;
    }
}
