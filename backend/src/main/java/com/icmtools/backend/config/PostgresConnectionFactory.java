package com.icmtools.backend.config;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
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

    public PostgresConnectionFactory(Environment environment) {
        String host = environment.getProperty("Host");
        if (host == null) {
            this.url = required(environment.getProperty("PGSQL_CONNECTION"), "PGSQL_CONNECTION");
            this.username = required(environment.getProperty("PGSQL_USERNAME"), "PGSQL_USERNAME");
            this.password = environment.getRequiredProperty("PGSQL_PASSWORD");
            return;
        }

        Map<String, String> values = new LinkedHashMap<>();
        if (host.contains(";")) {
            parseConnectionString("Host=" + host, values);
        } else {
            values.put("host", host);
            for (String key : new String[] {"Port", "Database", "Username", "Password", "SslMode"}) {
                String value = environment.getProperty(key);
                if (value != null) {
                    values.put(key.toLowerCase(Locale.ROOT), value);
                }
            }
        }

        host = required(values.get("host"), "Host");
        if (host.matches(".*[\\s/?#@;].*")) {
            throw new IllegalArgumentException("Host PostgreSQL no valido");
        }
        String port = required(values.get("port"), "Port");
        try {
            int portNumber = Integer.parseInt(port);
            if (portNumber < 1 || portNumber > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Port PostgreSQL no valido", ex);
        }
        String database = required(values.get("database"), "Database");
        this.username = required(values.get("username"), "Username");
        if (!values.containsKey("password")) {
            throw new IllegalArgumentException("Falta Password para PostgreSQL");
        }
        this.password = values.get("password");
        String sslMode = switch (required(values.get("sslmode"), "SslMode").toLowerCase(Locale.ROOT)) {
            case "disable" -> "disable";
            case "allow" -> "allow";
            case "prefer" -> "prefer";
            case "require" -> "require";
            case "verifyca", "verify-ca" -> "verify-ca";
            case "verifyfull", "verify-full" -> "verify-full";
            default -> throw new IllegalArgumentException("SslMode PostgreSQL no valido");
        };
        this.url = "jdbc:postgresql://" + host + ":" + port + "/"
                + URLEncoder.encode(database, StandardCharsets.UTF_8).replace("+", "%20")
                + "?sslmode=" + sslMode;
    }

    public DataSource createDataSource() {
        return new DriverManagerDataSource(url, username, password);
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Falta " + name + " para PostgreSQL");
        }
        return value.trim();
    }

    private static void parseConnectionString(String connection, Map<String, String> values) {
        for (String part : connection.split(";", -1)) {
            if (part.isBlank()) {
                continue;
            }
            int separator = part.indexOf('=');
            if (separator <= 0) {
                throw new IllegalArgumentException("Campo de conexion PostgreSQL no valido");
            }
            String key = part.substring(0, separator).trim().toLowerCase(Locale.ROOT);
            if (!key.matches("host|port|database|username|password|sslmode")
                    || values.containsKey(key)) {
                throw new IllegalArgumentException("Campo de conexion PostgreSQL desconocido o duplicado");
            }
            values.put(key, part.substring(separator + 1).trim());
        }
    }
}
