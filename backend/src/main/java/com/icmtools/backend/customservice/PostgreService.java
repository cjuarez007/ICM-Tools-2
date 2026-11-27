package com.icmtools.backend.customservice;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.config.PostgresConnectionFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

@Service
@Lazy
public class PostgreService {

    private static final Pattern KEY_PLACEHOLDER = Pattern.compile("@Key1Value@|@Key1Field@");
    private final DataSource dataSource;
    private final Log log;

    /**
     * Crea el servicio con la configuracion PostgreSQL y el registro de errores.
     *
     * @param connectionFactory fabrica de conexiones PostgreSQL
     * @param log servicio de registro y notificacion de errores
     */
    public PostgreService(PostgresConnectionFactory connectionFactory, Log log) {
        this.dataSource = connectionFactory.createDataSource();
        this.log = log;
    }

    /**
     * Ejecuta la funcion que administra los intentos de carga.
     *
     * @param user usuario asociado al intento
     * @param key clave asociada al intento
     * @param action accion que se ejecutara
     * @return cantidad de intentos, o cero si la consulta no devuelve un valor
     * @throws SQLException si falla la conexion o la consulta
     */
    public int actionTryCount(String user, String key, String action) throws SQLException {
        String sql = "SELECT attempts FROM public.fn_icmtools_manage_upload_attempts(?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, user);
            statement.setString(2, key);
            statement.setString(3, action);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }

    /**
     * Ejecuta el procedimiento que reinicia todos los contadores de intentos.
     *
     * @throws SQLException si falla la conexion o el procedimiento
     */
    public void actionResetAll() throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("CALL public.\"ResetAll\"()")) {
            statement.execute();
        }
    }

    /**
     * Aborta una carga utilizando la configuracion de la pantalla en PostgreSQL.
     * Los errores se registran y notifican, y se propagan al llamador.
     *
     * @param user usuario cuya carga se abortara
     * @param screen pantalla que identifica la configuracion de la carga
     * @throws SQLException si falla la conexion o una operacion de base de datos
     * @throws IllegalStateException si la pantalla no tiene una tabla configurada
     */
    public void abortLoad(String user, String screen) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            ScreenConfig config;
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM \"GetScreenMap\"(?)")) {
                statement.setString(1, screen);
                try (ResultSet result = statement.executeQuery()) {
                    config = result.next() ? readScreenConfig(result) : null;
                }
            }

            if (config == null || config.table.isBlank()) {
                String message = "La Pantalla " + screen + " no esta mapeada en PostgreService.";
                IllegalStateException error = new IllegalStateException(message);
                try {
                    log.insertApplicationLog(screen, "AbortLoad", "Error", message);
                } catch (SQLException | RuntimeException logError) {
                    error.addSuppressed(logError);
                }
                throw error;
            }

            String userLiteral = "'" + (user == null ? "" : user.replace("'", "''")) + "'";
            String key1Identifier = "\"" + config.key1Field.replace("\"", "\"\"") + "\"";
            String key2Query = KEY_PLACEHOLDER.matcher(config.key2Value).replaceAll(match ->
                    Matcher.quoteReplacement(match.group().equals("@Key1Value@") ? userLiteral : key1Identifier));
            try (PreparedStatement statement = connection.prepareStatement(
                    "CALL public.\"AbortLoad\"(?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                statement.setString(1, config.table);
                statement.setString(2, config.key1Field);
                statement.setString(3, user);
                statement.setString(4, config.key2Field);
                statement.setString(5, key2Query);
                statement.setString(6, config.statusField);
                statement.setString(7, config.statusValue);
                statement.setString(8, config.messageField);
                statement.setString(9, config.messageValue);
                statement.execute();
            }
        } catch (SQLException | RuntimeException error) {
            try {
                log.insertApplicationLog(screen, "AbortLoad", "Error",
                        "Ocurrio un error al abortar la carga: " + error + ".");
            } catch (SQLException | RuntimeException logError) {
                error.addSuppressed(logError);
            }
            try {
                log.notificacionError(error, screen + " - AbortLoad");
            } catch (SQLException | IOException | RuntimeException notificationError) {
                error.addSuppressed(notificationError);
            }
            throw error;
        }
    }

    private static ScreenConfig readScreenConfig(ResultSet result) throws SQLException {
        ScreenConfig config = new ScreenConfig();
        config.table = readScreenValue(result, "Table");
        config.key1Field = readScreenValue(result, "Key1Field");
        config.key1Value = readScreenValue(result, "Key1Value");
        config.key2Field = readScreenValue(result, "Key2Field");
        config.key2Value = readScreenValue(result, "Key2Value");
        config.statusField = readScreenValue(result, "StatusField");
        config.statusValue = readScreenValue(result, "StatusValue");
        config.messageField = readScreenValue(result, "MessageField");
        config.messageValue = readScreenValue(result, "MessageValue");
        return config;
    }

    private static String readScreenValue(ResultSet result, String column) throws SQLException {
        String value = result.getString(column);
        return value == null ? "" : value.trim();
    }

    private static class ScreenConfig {
        public String table;
        public String key1Field;
        public String key1Value;
        public String key2Field;
        public String key2Value;
        public String statusField;
        public String messageField;
        public String statusValue;
        public String messageValue;
    }
}
