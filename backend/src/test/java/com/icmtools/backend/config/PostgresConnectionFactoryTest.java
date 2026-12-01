package com.icmtools.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.StringReader;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.env.MockEnvironment;

class PostgresConnectionFactoryTest {

    @Test
    void acceptsSemicolonSeparatedPropertiesFileEntry() throws Exception {
        Properties properties = new Properties();
        properties.load(new StringReader(
                "Host=db.example;Port=5432;Database=my db;Username=user;Password=secret=1;SslMode=VerifyFull\n"));
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addFirst(new PropertiesPropertySource("env-file", properties));

        DriverManagerDataSource ds = dataSource(env);
        assertEquals("jdbc:postgresql://db.example:5432/my%20db?sslmode=verify-full", ds.getUrl());
        assertEquals("user", ds.getUsername());
        assertEquals("secret=1", ds.getPassword());
    }

    @Test
    void acceptsSeparateVariablesAndPrefersThemToLegacySettings() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("Host", "db.example")
                .withProperty("Port", "5433")
                .withProperty("Database", "icm")
                .withProperty("Username", "user")
                .withProperty("Password", "secret;value")
                .withProperty("SslMode", "Require")
                .withProperty("PGSQL_CONNECTION", "jdbc:postgresql://old/old")
                .withProperty("PGSQL_USERNAME", "old")
                .withProperty("PGSQL_PASSWORD", "old");
        DriverManagerDataSource ds = dataSource(env);
        assertEquals("jdbc:postgresql://db.example:5433/icm?sslmode=require", ds.getUrl());
        assertEquals("user", ds.getUsername());
        assertEquals("secret;value", ds.getPassword());
    }

    @Test
    void preservesLegacyJdbcConfiguration() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("PGSQL_CONNECTION", "jdbc:postgresql://db.example/icm")
                .withProperty("PGSQL_USERNAME", "user")
                .withProperty("PGSQL_PASSWORD", "secret");
        assertEquals("jdbc:postgresql://db.example/icm", dataSource(env).getUrl());
    }

    @Test
    void rejectsIncompleteOrInvalidFields() {
        MockEnvironment env = new MockEnvironment().withProperty("Host",
                "db.example;Port=invalid;Database=icm;Username=user;Password=secret;SslMode=Require");
        assertThrows(IllegalArgumentException.class, () -> new PostgresConnectionFactory(env));
        env.setProperty("Host", "db.example;Port=5432;Database=icm;Username=user;SslMode=Require");
        assertThrows(IllegalArgumentException.class, () -> new PostgresConnectionFactory(env));
    }

    private DriverManagerDataSource dataSource(MockEnvironment env) {
        return (DriverManagerDataSource) new PostgresConnectionFactory(env).createDataSource();
    }
}
