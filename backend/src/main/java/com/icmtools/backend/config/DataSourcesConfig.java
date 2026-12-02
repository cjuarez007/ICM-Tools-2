package com.icmtools.backend.config;

import javax.sql.DataSource;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Conexion opcional a la base ICM de origen de los catalogos.
 */
@Configuration
@EnableConfigurationProperties(IcmToolsProperties.class)
public class DataSourcesConfig {

    @Bean(name = "icmJdbcTemplate", defaultCandidate = false)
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
