package com.icmtools.backend.appcode;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import com.icmtools.security.domain.entities.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

    @Component
    @Lazy
    public class Log {

        private static final Logger LOGGER = LoggerFactory.getLogger(com.icmtools.backend.appcode.Log.class);
        private static final String INSERT_ACTIVITY_SQL =
                "CALL public.spicmtoolsactivityloginsert(?, ?, ?, ?, ?, ?)";
        private static final long MAX_CSV_SIZE = 15L * 1024 * 1024;
        private final DataSource dataSource;
        private final Path uploadedFilesDirectory;
        private ObjectProvider<PlantillaCorreo> plantillas;

        public Log(
                DataSource dataSource,
                @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String uploadedFilesDirectory,
                ObjectProvider<PlantillaCorreo> plantillas) {

            this.dataSource = dataSource;
            this.uploadedFilesDirectory = Path.of(uploadedFilesDirectory);
            this.plantillas = plantillas;
        }

    @Autowired
    void configurarPlantillas(ObjectProvider<PlantillaCorreo> plantillas) {
        this.plantillas = plantillas;
    }

    private DataSource obtenerDataSource() {
        if (dataSource == null) {
            throw new IllegalStateException("Log debe obtenerse desde el contexto de Spring");
        }
        return dataSource;
    }

    /**
     * Registra una actividad con los datos predeterminados cuando no hay sesion.
     *
     * @param moduleName modulo asociado a la actividad
     * @param eventType tipo de evento
     * @param description descripcion del evento
     * @throws SQLException si no es posible conectar o registrar la actividad
     */
    public void noSessionInsertLog(String moduleName, String eventType, String description) throws SQLException {
        insertActivityLog("ICMTools", "FEMCOEPPRD", moduleName, eventType, description, "0.0.0.0");
    }

    /**
     * Registra una actividad con los datos del usuario y la direccion de la solicitud.
     * Si no hay solicitud, sesion o usuario, registra la actividad sin sesion.
     *
     * @param moduleName modulo asociado a la actividad
     * @param eventType tipo de evento
     * @param description descripcion del evento
     * @throws SQLException si no es posible conectar o registrar la actividad
     * @throws IllegalStateException si el atributo User no es un usuario compatible
     */
    public void insertLog(String moduleName, String eventType, String description) throws SQLException {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            noSessionInsertLog(moduleName, eventType, description);
            return;
        }

        HttpServletRequest request = servletAttributes.getRequest();
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (sessionUser == null) {
            noSessionInsertLog(moduleName, eventType, description);
            return;
        }
        if (!(sessionUser instanceof User user)) {
            throw new IllegalStateException("El atributo User de la sesion tiene un tipo incompatible");
        }
        insertActivityLog(user.email(), user.model(), moduleName, eventType, description,
                request.getRemoteAddr());
    }

    private void insertActivityLog(String email, String model, String moduleName, String eventType,
            String description, String host) throws SQLException {
        try (Connection connection = obtenerDataSource().getConnection()) {
            try (PreparedStatement command = connection.prepareStatement(INSERT_ACTIVITY_SQL)) {
                command.setString(1, email);
                command.setString(2, model);
                command.setString(3, moduleName);
                command.setString(4, eventType);
                command.setString(5, description);
                command.setString(6, host);
                command.execute();
            } catch (SQLException ex) {
                LOGGER.error("Error de PostgreSQL: {}", ex.getMessage());
                throw ex;
            }
        }
    }

    /**
     * Registra un evento en el log de la aplicacion.
     *
     * @param moduleName modulo asociado al evento
     * @param eventType tipo de evento
     * @param logType tipo de registro
     * @param description descripcion del evento
     * @throws SQLException si no es posible conectar o registrar el evento
     */
    public void insertApplicationLog(String moduleName, String eventType, String logType, String description)
            throws SQLException {
        String sqlCommand = "CALL \"spICMToolsApplicationLogInsert\"(?, ?, ?, ?)";
        try (Connection connection = obtenerDataSource().getConnection();
                PreparedStatement command = connection.prepareStatement(sqlCommand)) {
            command.setString(1, moduleName);
            command.setString(2, eventType);
            command.setString(3, logType);
            command.setString(4, description);
            command.execute();
        }
    }

    /**
     * Prepara una notificacion de error con la pantalla predeterminada.
     *
     * @param appException excepcion que se notificara; puede ser nula
     * @throws SQLException si falla la consulta o el registro de un error
     * @throws IOException si falla la generacion o eliminacion del CSV
     */
    public void notificacionError(Exception appException) throws SQLException, IOException {
        notificacionError(appException, "- Sin Especificar -");
    }

    /**
     * Prepara la notificacion y solicita su envio mediante la plantilla 9.
     * Incluye los valores de sesion en el contenido de la notificacion.
     *
     * @param appException excepcion que se notificara; puede ser nula
     * @param pantalla pantalla asociada al error
     * @throws SQLException si falla la consulta o el registro de un error
     * @throws IOException si falla la generacion o eliminacion del CSV
     * @throws UnsupportedOperationException mientras el servicio de correo no este disponible
     */
    public void notificacionError(Exception appException, String pantalla) throws SQLException, IOException {
        Objects.requireNonNull(pantalla, "La pantalla no puede ser null");
        try (ArchivoNotificacion archivo = new ArchivoNotificacion()) {
            RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
            HttpServletRequest request = attributes instanceof ServletRequestAttributes servletAttributes
                    ? servletAttributes.getRequest() : null;
            HttpSession session = request == null ? null : request.getSession(false);

            String mensaje = appException == null ? "- Sin Informaci\u00f3n -"
                    : HtmlUtils.htmlEscape(Objects.toString(appException.getMessage(), ""));
            String source = appException == null || appException.getStackTrace().length == 0
                    ? "- Sin Informaci\u00f3n -" : appException.getStackTrace()[0].getClassName();
            String stack = appException == null ? "- Sin Informaci\u00f3n -"
                    : HtmlUtils.htmlEscape(truncar(textoTraza(appException), 8000));
            String inner = appException == null || appException.getCause() == null
                    ? " - Sin Informaci\u00f3n - "
                    : HtmlUtils.htmlEscape(truncar(textoTraza(appException.getCause()), 3000));

            String csv = session == null ? "" : generarArchivoCsv(pantalla);
            if ("TAMA\u00d1O_EXCESIVO".equals(csv)) {
                mensaje += " <br/><b>NOTA</b>: El archivo CSV no fue procesado, ya que excede el l\u00edmite de tama\u00f1o permitido.";
            } else if (!csv.isEmpty()) {
                archivo.path = Path.of(csv);
            }

            Map<String, String> parametros = new LinkedHashMap<>();
            parametros.put("@Pantalla", HtmlUtils.htmlEscape(pantalla));
            parametros.put("@ExceptionDate", DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.MEDIUM)
                    .format(LocalDateTime.now()));
            parametros.put("@IP", HtmlUtils.htmlEscape(session == null ? "0.0.0.0" : request.getRemoteAddr()));
            parametros.put("@SessionValues", valoresSesion(session));
            parametros.put("@ExceptionSource", HtmlUtils.htmlEscape(source));
            parametros.put("@ExceptionCode", "- Sin Informaci\u00f3n -");
            parametros.put("@ExceptionMessage", mensaje);
            parametros.put("@StackTrace", stack);
            parametros.put("@InnerException", inner);

            if (plantillas == null) {
                throw new IllegalStateException("Log debe obtenerse desde el contexto de Spring");
            }
            PlantillaCorreo correo = plantillas.getObject();
            correo.setArchivoAdjunto(csv);
            correo.setParametros(parametros);
            correo.enviar(9);
        } catch (SQLException | IOException | RuntimeException ex) {
            registrarErrorNotificacion(ex);
            throw ex;
        }
    }

    private String textoTraza(Throwable exception) {
        StringWriter writer = new StringWriter();
        exception.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }

    private String valoresSesion(HttpSession session) {
        StringBuilder rows = new StringBuilder();
        if (session != null) {
            Enumeration<String> keys = session.getAttributeNames();
            while (keys.hasMoreElements()) {
                String key = keys.nextElement();
                Object value = session.getAttribute(key);
                if ("User".equals(key) && value instanceof User user) {
                    agregarFilaSesion(rows, "Email", Objects.toString(user.email(), "- NOTHING -"));
                    agregarFilaSesion(rows, "Model", Objects.toString(user.model(), "- NOTHING -"));
                    //agregarFilaSesion(rows, "Name", Objects.toString(user.getName(), "- NOTHING -"));
                    //agregarFilaSesion(rows, "Authenticated", Boolean.toString(user.isAuthenticated()));
                    //agregarFilaSesion(rows, "DataBase", Objects.toString(user.getDataBase(), "- NOTHING -"));
                } else {
                    agregarFilaSesion(rows, key, Objects.toString(value, "- NOTHING -"));
                }
            }
        }
        if (rows.length() == 0) {
            agregarFilaSesion(rows, "- Ninguna -", "- Sin sesi\u00f3n activa -");
        }
        return rows.toString();
    }

    private void agregarFilaSesion(StringBuilder rows, String key, String value) {
        rows.append("<tr><td style='padding: 8px 12px;'>").append(HtmlUtils.htmlEscape(key))
                .append("</td><td style='padding: 8px 12px;'>").append(HtmlUtils.htmlEscape(value))
                .append("</td></tr>");
    }

    private void registrarErrorNotificacion(Exception error) {
        try {
            insertApplicationLog("Log", "NotificacionError", "Error", error.getMessage());
        } catch (SQLException | RuntimeException logError) {
            error.addSuppressed(logError);
        }
    }

    private class ArchivoNotificacion implements AutoCloseable {
        private Path path;

        @Override
        public void close() throws IOException {
            if (path != null) {
                Files.deleteIfExists(path);
            }
        }
    }

    /**
     * Genera un CSV con las excepciones correspondientes a los datos de la sesion.
     *
     * @param pantalla pantalla para la cual se solicitan los datos
     * @return ruta del CSV, cadena vacia si no hay datos o TAMA&Ntilde;O_EXCESIVO si supera el limite
     * @throws SQLException si falla la consulta o el registro de un error
     * @throws IOException si no se puede generar el archivo
     * @throws IllegalStateException si no hay sesion o sus atributos tienen tipos incompatibles
     */
    private String generarArchivoCsv(String pantalla) throws SQLException, IOException {
        Objects.requireNonNull(pantalla, "La pantalla no puede ser null");
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            throw new IllegalStateException("No hay una solicitud HTTP disponible");
        }
        HttpSession session = servletAttributes.getRequest().getSession(false);
        if (session == null) {
            throw new IllegalStateException("No hay una sesion disponible");
        }
        Object sessionUser = session.getAttribute("User");
        if (sessionUser != null && !(sessionUser instanceof User)) {
            throw new IllegalStateException("El atributo User de la sesion tiene un tipo incompatible");
        }
        User user = (User) sessionUser;

        if (!"excepciones".equalsIgnoreCase(pantalla)) {
            return "";
        }
        Object sociedadValue = session.getAttribute("Sociedad");
        Object divisionValue = session.getAttribute("DivisionPersonal");
        if ((sociedadValue != null && !(sociedadValue instanceof String))
                || (divisionValue != null && !(divisionValue instanceof String))) {
            throw new IllegalStateException("Los atributos Sociedad y DivisionPersonal deben ser cadenas");
        }
        String sociedad = (String) sociedadValue;
        String division = (String) divisionValue;
        if (sociedad == null || sociedad.isEmpty() || division == null || division.isEmpty()) {
            return "";
        }

        try {
            List<String> columns = new ArrayList<>();
            List<List<Object>> rows = new ArrayList<>();
            try (Connection connection = obtenerDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "SELECT * FROM \"Excepciones_NotificacionError\"(?, ?, ?)")) {
                statement.setString(1, user == null ? null : user.email());
                statement.setString(2, sociedad);
                statement.setString(3, division);
                try (ResultSet result = statement.executeQuery()) {
                    ResultSetMetaData metadata = result.getMetaData();
                    int columnCount = metadata.getColumnCount();
                    for (int i = 1; i <= columnCount; i++) {
                        columns.add(metadata.getColumnLabel(i));
                    }
                    while (result.next()) {
                        List<Object> row = new ArrayList<>(columnCount);
                        for (int i = 1; i <= columnCount; i++) {
                            row.add(result.getObject(i));
                        }
                        rows.add(row);
                    }
                }
            }
            if (rows.isEmpty()) {
                return "";
            }
            String archivo = dataTableToCsv(columns, rows, pantalla + "_" + UUID.randomUUID() + ".csv");
            return validarTamanoCsv(archivo) ? archivo : "TAMA\u00d1O_EXCESIVO";
        } catch (SQLException | IOException ex) {
            try {
                insertApplicationLog("Log", "GenerarArchivoCsv", "Error", ex.getMessage());
            } catch (SQLException logError) {
                ex.addSuppressed(logError);
            }
            throw ex;
        }
    }

    /**
     * Escribe columnas y filas en un archivo CSV temporal codificado en UTF-8.
     *
     * @param columns nombres de columnas en el orden de los valores
     * @param rows filas cuyos valores nulos se escriben como campos vacios
     * @param fileName nombre del archivo en el directorio de archivos temporales
     * @return ruta absoluta del archivo escrito
     * @throws IOException si no es posible escribir el archivo
     */
    private String dataTableToCsv(List<String> columns, List<? extends List<?>> rows, String fileName)
            throws IOException {
        Objects.requireNonNull(columns, "Las columnas no pueden ser null");
        Objects.requireNonNull(rows, "Las filas no pueden ser null");
        Objects.requireNonNull(fileName, "El nombre de archivo no puede ser null");
        Path name = Path.of(fileName);
        if (fileName.isBlank() || name.isAbsolute() || name.getNameCount() != 1
                || fileName.equals(".") || fileName.equals("..")
                || fileName.indexOf('/') >= 0 || fileName.indexOf('\\') >= 0) {
            throw new IllegalArgumentException("El nombre de archivo no es valido");
        }
        for (String column : columns) {
            Objects.requireNonNull(column, "El nombre de columna no puede ser null");
        }
        for (List<?> row : rows) {
            Objects.requireNonNull(row, "La fila no puede ser null");
            if (row.size() != columns.size()) {
                throw new IllegalArgumentException("Todas las filas deben tener la misma cantidad de columnas");
            }
        }

        if (uploadedFilesDirectory == null) {
            throw new IllegalStateException("Log debe obtenerse desde el contexto de Spring");
        }
        Path directory = uploadedFilesDirectory.toAbsolutePath().normalize();
        Path file = directory.resolve(name);
        try {
            Files.createDirectories(directory);
            try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE,
                    LinkOption.NOFOLLOW_LINKS)) {
                writer.write('\ufeff');
                writer.write(columns.stream().map(this::envolverCsv).collect(Collectors.joining(",")));
                writer.write("\r\n");
                for (List<?> row : rows) {
                    writer.write(row.stream().map(value -> envolverCsv(csvValue(value)))
                            .collect(Collectors.joining(",")));
                    writer.write("\r\n");
                }
            }
        } catch (IOException ex) {
            try {
                insertApplicationLog("Log", "DataTableToCsv", "Error", ex.getMessage());
            } catch (SQLException logError) {
                ex.addSuppressed(logError);
            }
            throw ex;
        }
        return file.toString();
    }

    /**
     * Comprueba que el CSV no supere 15 MiB y elimina el archivo si excede el limite.
     *
     * @param archivoCsv ruta del archivo que se va a comprobar
     * @return false si el archivo excede el limite o ocurre un error; true si es valido o no existe
     * @throws SQLException si no es posible registrar un error de validacion
     */
    private boolean validarTamanoCsv(String archivoCsv) throws SQLException {
        if (archivoCsv == null || archivoCsv.isEmpty()) {
            return true;
        }
        try {
            Path archivo = Path.of(archivoCsv);
            BasicFileAttributes attributes;
            try {
                attributes = Files.readAttributes(archivo, BasicFileAttributes.class);
            } catch (NoSuchFileException ex) {
                return true;
            }
            if (!attributes.isRegularFile() || attributes.size() <= MAX_CSV_SIZE) {
                return true;
            }
            Files.delete(archivo);
            return false;
        } catch (InvalidPathException ex) {
            return true;
        } catch (IOException | SecurityException ex) {
            insertApplicationLog("Log", "GenerarArchivoCsv", "Error", ex.getMessage());
            return false;
        }
    }

    /**
     * Convierte un valor de celda a texto para su posterior escape en CSV.
     *
     * @param value valor de la celda, que puede ser nulo
     * @return representacion textual de la celda
     */
    private String csvValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Boolean bool) {
            return bool ? "True" : "False";
        }
        return value.toString();
    }

    /**
     * Encierra un valor entre comillas y escapa sus comillas para CSV.
     *
     * @param valor texto a envolver
     * @return valor preparado para CSV
     */
    private String envolverCsv(String valor) {
        return "\"" + valor.replace("\"", "\"\"") + "\"";
    }

    /**
     * Limita el texto e indica cuantos caracteres fueron omitidos.
     *
     * @param texto texto a truncar; si es nulo o vacio se utiliza un mensaje predeterminado
     * @param maxLength longitud maxima antes del mensaje de truncamiento
     * @return texto original, truncado o mensaje predeterminado
     */
    private String truncar(String texto, int maxLength) {
        if (texto == null || texto.isEmpty()) {
            return "- Sin Informaci\u00f3n -";
        }
        if (texto.length() <= maxLength) {
            return texto;
        }
        return texto.substring(0, maxLength) + "\r\n[TRUNCADO \u2013 "
                + (texto.length() - maxLength) + " caracteres omitidos]";
    }
}
