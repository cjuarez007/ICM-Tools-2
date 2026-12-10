package com.icmtools.bonostransporte.services;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.backend.customservice.PostgreService;
import com.icmtools.bonostransporte.dto.BonosTransporteInsertDataRequest;
import com.icmtools.bonostransporte.infrastructure.BonosTransporteBulkColumnMapping;
import com.icmtools.files.application.services.FileService;
import com.icmtools.integrations.application.dto.IcmQueryResponseDto;
import com.icmtools.integrations.application.mappers.IcmQueryMapper;
import com.icmtools.shared.notificacioncarga.infrastructure.NotificacionCarga;
import com.icmtools.shared.notificacioncarga.infrastructure.NotificacionCarga.TipoCarga;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.queriesicm.infrastructure.QueriesICM;
import com.icmtools.shared.sanitización.SanitizacionClass;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyIn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.HtmlUtils;

@RestController
@RequestMapping("/bonostransporte")
public class BonosTransporteController {
    private static final Logger LOGGER = LoggerFactory.getLogger(BonosTransporteController.class);
    private static final String NOMBRE_PANTALLA = "Bonos de Transporte";
    static final String CONTEXTO_CARGA = "BonosTransporteContextoCarga";
    private static final byte[] COPY_HEADER = {
            'P', 'G', 'C', 'O', 'P', 'Y', '\n', (byte) 0xff, '\r', '\n', 0,
            0, 0, 0, 0, 0, 0, 0, 0
    };
    private static final LocalDate POSTGRES_EPOCH = LocalDate.of(2000, 1, 1);
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            dateFormat("dd/MM/uuuu"),
            dateFormat("dd-MM-uuuu"),
            dateFormat("uuuu-MM-dd"),
            dateFormat("uuuu/MM/dd"));

    private final DataSource dataSource;
    private final Log log;
    private final PostgreService postgreService;
    private final SanitizacionClass sanitizacion;
    private final FileService fileService;
    private final QueriesICM queriesICM;
    private final FileClass fileClass;
    private final Path uploadFolder;
    private final NotificacionCarga notificacionCarga;

    public BonosTransporteController(DataSource dataSource, @Lazy Log log, @Lazy PostgreService postgreService,
            SanitizacionClass sanitizacion, FileService fileService, QueriesICM queriesICM,
            FileClass fileClass, @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String uploadRoot,
            NotificacionCarga notificacionCarga) {
        this.dataSource = dataSource;
        this.log = log;
        this.postgreService = postgreService;
        this.sanitizacion = sanitizacion;
        this.fileService = fileService;
        this.queriesICM = queriesICM;
        this.fileClass = fileClass;
        this.uploadFolder = Path.of(uploadRoot).resolve("BonosTransporte");
        this.notificacionCarga = notificacionCarga;
    }

    @PostMapping(value = "/uploadfile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadFile(@RequestParam("file") MultipartFile file,
            HttpServletRequest request) throws IOException, SQLException {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (!(sessionUser instanceof User user) || user.getEmail() == null || user.getEmail().isBlank()) {
            LOGGER.warn("No se pudo cargar el archivo: no hay usuario de sesion con correo.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String email = user.getEmail();
        if (!email.equals(fileClass.getSafeFileName(email)) || email.equals(".") || email.equals("..")
                || email.contains("/") || email.contains("\\")) {
            LOGGER.warn("No se pudo cargar el archivo: el usuario de sesion no es valido.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank() || file.isEmpty()) {
            LOGGER.warn("Se rechazo la carga de un archivo sin nombre o vacio.");
            return ResponseEntity.badRequest().build();
        }
        String filename = originalName.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1);
        String lowerName = filename.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".csv")) {
            LOGGER.warn("Se rechazo la carga de un archivo con extension no permitida.");
            return ResponseEntity.badRequest().build();
        }
        if (file.getSize() > 100L * 1024 * 1024) {
            LOGGER.warn("Se rechazo la carga de un archivo que supera 100 MB.");
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).build();
        }
        fileClass.saveUploadedFile(file, uploadFolder.toString(), email);
        log.insertLog("Bonos Transporte", "ARCHIVO IMPORTADO", "Archivo de Bono de Transporte importado");
        return ResponseEntity.ok(Map.of("d", true, "r", "Archivo cargado correctamente"));
    }

    @GetMapping("/access")
    public ResponseEntity<Map<String, String>> access(HttpServletRequest request) throws SQLException {
        User user = catalogSessionUser(request);
        if (user == null) {
            LOGGER.warn("No se pudo acceder a Bonos de Transporte: no hay usuario de sesion valido.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }
        log.insertLog("Bonos Transporte", "ACCESO", "Acceso a Bono de Transporte");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("model", user.getModel()));
    }

    @GetMapping("/societies")
    public ResponseEntity<List<SociedadDto>> getAllSocieties(HttpServletRequest request) {
        User user = catalogSessionUser(request);
        if (user == null) {
            LOGGER.warn("No se pudieron consultar las sociedades: no hay usuario de sesion valido.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        IcmQueryResponseDto response = queriesICM.getQuery(6, catalogModel(user), Map.of("@Usuario", user.getEmail()));
        requireCatalogColumns(response, "idsociety", "description");
        List<SociedadDto> societies = IcmQueryMapper.mapResponse(response, SociedadDto.class);
        if (societies.stream().anyMatch(society -> society.IDSociety() == null || society.Description() == null)) {
            throw new IllegalStateException("La consulta de sociedades devuelve filas incompletas.");
        }
        return ResponseEntity.ok(societies);
    }

    @GetMapping("/personneldivisions")
    public ResponseEntity<List<PersonalDivisionDto>> getAllPersonnelDivisions(
            @RequestParam(name = "Society", required = false) String society,
            HttpServletRequest request) {
        User user = catalogSessionUser(request);
        if (user == null) {
            LOGGER.warn("No se pudieron consultar las divisiones: no hay usuario de sesion valido.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (society == null || society.isBlank() || society.length() > 1024
                || society.indexOf('\\') >= 0 || society.codePoints().anyMatch(Character::isISOControl)) {
            LOGGER.warn("No se pudieron consultar las divisiones: sociedad invalida.");
            return ResponseEntity.badRequest().build();
        }

        IcmQueryResponseDto response = queriesICM.getQuery(5, catalogModel(user),
                Map.of("@Usuario", user.getEmail(), "@Sociedad", society));
        requireCatalogColumns(response, "personaldivision", "description");
        List<PersonalDivisionDto> divisions = IcmQueryMapper.mapResponse(response, PersonalDivisionDto.class);
        if (divisions.stream().anyMatch(division -> division.personalDivision() == null
                || division.description() == null)) {
            throw new IllegalStateException("La consulta de divisiones devuelve filas incompletas.");
        }
        return ResponseEntity.ok(divisions);
    }

    private static User catalogSessionUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute("User");
        if (value instanceof User user && user.getEmail() != null && !user.getEmail().isBlank()
                && user.getModel() != null && !user.getModel().isBlank()) {
            return user;
        }
        return null;
    }

    private static String catalogModel(User user) {
        return "DEBUG".equalsIgnoreCase(user.getModel()) ? "femcoepdev" : user.getModel();
    }

    private static void requireCatalogColumns(IcmQueryResponseDto response, String... requiredColumns) {
        for (String required : requiredColumns) {
            if (response.columnDefinitions().stream()
                    .noneMatch(column -> required.equalsIgnoreCase(column.name()))) {
                throw new IllegalStateException("La consulta del catalogo no devuelve las columnas esperadas.");
            }
        }
    }

    @PostMapping("/ValidateInfo")
    public ResponseEntity<Map<String, Object>> validateInfo(HttpServletRequest httpRequest) throws SQLException {
        User user = null;
        ContextoCarga carga = null;
        ResponseEntity<Map<String, Object>> response;
        boolean hasConflicts;
        try {
            HttpSession session = httpRequest.getSession(false);
            Object sessionUser = session == null ? null : session.getAttribute("User");
            if (sessionUser instanceof User currentUser) {
                user = currentUser;
            }
            if (session == null || user == null) {
                LOGGER.warn("No se pudo validar la informacion: no hay usuario de sesion.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            Object stored = session.getAttribute(CONTEXTO_CARGA);
            if (!(stored instanceof ContextoCarga current) || current.personnelDivision() == null
                    || current.personnelDivision().isBlank()) {
                LOGGER.warn("No se pudo validar la informacion: no hay contexto de carga valido en la sesion.");
                return ResponseEntity.status(HttpStatus.CONFLICT).build();
            }
            carga = current;
            ValidationContext context = validationContext(user, carga.lot());
            List<Map<String, Object>> responseT = validarCarga(context.lot());
            if (responseT.isEmpty()) {
                resetIntentos(user.getEmail(), carga.personnelDivision());
                hasConflicts = false;
                response = ResponseEntity.ok(Map.of("d", Map.of("Success", true, "HasConflicts", false)));
            } else {
                String errorsString = "<table id='Table' class='table table-sm table-hover'>"
                        + "<thead><tr><th>Fila del Excel</th><th>Empleado</th><th>Mensaje</th></tr></thead> "
                        + "<tbody> @LISTA@</tbody> </table>";
                String errorsList = construirFilasErrores(responseT);
                String filePath = fileService.buildXlsx(responseT, "BonosTransporte_Conflictos");
                resetIntentos(user.getEmail(), carga.personnelDivision());
                hasConflicts = true;
                response = ResponseEntity.ok(Map.of("d", Map.of(
                        "Success", true,
                        "HasConflicts", true,
                        "DownloadId", filePath,
                        "Html", errorsString.replace("@LISTA@", errorsList))));
            }
        } catch (Exception ex) {
            handleValidateFailure(ex, user, carga == null ? null : carga.personnelDivision());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
        if (hasConflicts) {
            log.insertLog("Bonos Transporte", "CARGA CON ERRORES",
                    "Se encontraron errores en la carga de Bono de Transporte");
        } else {
            log.insertLog("Bonos Transporte", "CARGA EXITOSA",
                    "Carga de Bono de Transporte realizada con exito");
            notificacionCarga.enviar(TipoCarga.COMPLETA, NOMBRE_PANTALLA);
        }
        return response;
    }

    static ValidationContext validationContext(User user, Number lot) {
        String model = "DEBUG".equals(user.getModel()) ? "femcoepqa" : user.getModel();
        return new ValidationContext(model, lot.longValue());
    }

    record ValidationContext(String model, long lot) {
    }

    record ContextoCarga(long lot, String personnelDivision) implements Serializable {
    }

    List<Map<String, Object>> validarCarga(long lot) {
        return new JdbcTemplate(dataSource).query(
                "SELECT * FROM public.\"BonoTransporteValidarCarga\"(?)",
                statement -> statement.setLong(1, lot),
                new ColumnMapRowMapper());
    }

    static String construirFilasErrores(List<Map<String, Object>> rows) {
        StringBuilder errors = new StringBuilder();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                errors.append("<tr><td>").append(valorHtml(row, "NumeroFila"))
                        .append("</td><td>").append(valorHtml(row, "Empleado"))
                        .append("</td><td>").append(valorHtml(row, "Mensaje"))
                        .append("</td></tr>");
            }
        }
        return errors.isEmpty() ? null : errors.toString();
    }

    private static String valorHtml(Map<String, Object> row, String column) {
        if (!row.containsKey(column)) {
            throw new IllegalStateException("Falta la columna de validacion: " + column);
        }
        return HtmlUtils.htmlEscape(Objects.toString(row.get(column), ""));
    }

    void handleValidateFailure(Exception error, User user, String personnelDivision) {
        String email = user == null ? null : user.getEmail();
        if (email != null && !email.isBlank() && personnelDivision != null && !personnelDivision.isBlank()) {
            try {
                postgreService.actionTryCount(email, personnelDivision, "INCREMENT");
            } catch (SQLException | RuntimeException countError) {
                recordSecondaryFailure(error, countError, "No se pudo incrementar el contador de intentos.");
            }
        } else {
            LOGGER.warn("No se pudo incrementar el contador de intentos: faltan usuario o division.");
        }
        try {
            log.insertLog(NOMBRE_PANTALLA, "ValidateInfoICM", "Ocurrio un error al validar la informacion.");
        } catch (SQLException | RuntimeException logError) {
            recordSecondaryFailure(error, logError, "No se pudo registrar el error de validacion.");
        }
        try {
            log.notificacionError(error, NOMBRE_PANTALLA);
        } catch (SQLException | IOException | RuntimeException notificationError) {
            recordSecondaryFailure(error, notificationError, "No se pudo notificar el error de validacion.");
        }
        if (email != null && !email.isBlank()) {
            try {
                postgreService.abortLoad(email, "BonosTranporte");
            } catch (SQLException | RuntimeException abortError) {
                recordSecondaryFailure(error, abortError, "No se pudo abortar la carga.");
            }
        } else {
            LOGGER.warn("No se pudo abortar la carga: no hay usuario de sesion.");
        }
        LOGGER.error("Fallo el procesamiento de ValidateInfo.");
    }

    private static void recordSecondaryFailure(Exception error, Exception secondary, String message) {
        if (error != secondary) {
            error.addSuppressed(secondary);
        }
        LOGGER.error(message);
    }

    @PostMapping("/insertData")
    public ResponseEntity<Map<String, Object>> insertData(
            @RequestBody BonosTransporteInsertDataRequest request, HttpServletRequest httpRequest) {
        Path filePath = null;
        User user = null;
        String etapa = "obtener sesion";
        try {
            HttpSession session = httpRequest.getSession(false);
            Object sessionUser = session == null ? null : session.getAttribute("User");
            if (sessionUser instanceof User currentUser) {
                user = currentUser;
            }
            etapa = "validar ruta";
            String[] sanitizedParams = sanitizacion.sanitizePathComponents(
                    request.getFileType(), request.getExtension());
            if (session == null || user == null || user.getEmail() == null || user.getEmail().isBlank()) {
                LOGGER.warn("No se pudo leer el archivo: no hay usuario de sesion con correo.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            etapa = "leer archivo";
            Object[][] excelArray = fileService.getExcelArray(
                    sanitizedParams[0], sanitizedParams[1], user.getEmail(), true);
            if (excelArray == null || excelArray.length <= 1) {
                return ResponseEntity.ok(Map.of("d", "No se encontraron filas válidas para insertar."));
            }
            if (request.getPersonnelDivision() == null || request.getPersonnelDivision().isBlank()) {
                LOGGER.warn("No se pudo insertar la carga: falta la division de personal.");
                return ResponseEntity.badRequest().build();
            }
            etapa = "crear lote";
            long lot = crearLote(request, user.getEmail());
            List<BonosTransporteBulkColumnMapping> mappings = List.of(
                    new BonosTransporteBulkColumnMapping("ExcelRowNumber", "NumeroFila", Types.INTEGER),
                    new BonosTransporteBulkColumnMapping("LoteId", Types.BIGINT, lot),
                    new BonosTransporteBulkColumnMapping("Empleado", "Empleado", Types.VARCHAR, 0),
                    new BonosTransporteBulkColumnMapping("Fecha", "Fecha", Types.DATE, 1),
                    new BonosTransporteBulkColumnMapping("CCNom", "CCNom", Types.VARCHAR, 2),
                    new BonosTransporteBulkColumnMapping("Monto", "Monto", Types.NUMERIC, 3),
                    new BonosTransporteBulkColumnMapping("Motivo", "Motivo", Types.VARCHAR, 4));
            etapa = "insertar detalles";
            bulkInsert("BonoTransporteDetalle", excelArray, mappings);
            etapa = "guardar contexto";
            session.setAttribute(CONTEXTO_CARGA, new ContextoCarga(lot, request.getPersonnelDivision()));
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("d", Map.of("Success", true));
            response.put("f", filePath);
            response.put("lote", lot);
            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            String sqlState = ex instanceof SQLException sqlError ? sqlError.getSQLState() : null;
            if (sqlState != null && sqlState.matches("[A-Za-z0-9]{5}")) {
                LOGGER.error("Error en insertData. Etapa: {}; tipo: {}; SQLState: {}.",
                        etapa, ex.getClass().getSimpleName(), sqlState);
            } else {
                LOGGER.error("Error en insertData. Etapa: {}; tipo: {}.",
                        etapa, ex.getClass().getSimpleName());
            }
            handleInsertFailure(ex, filePath, user, request);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private void resetIntentos(String email, String personnelDivision) {
        if (email == null || email.isBlank()) {
            LOGGER.warn("No se pudo reiniciar el contador de intentos: no hay usuario de sesion con correo.");
            return;
        }
        try {
            postgreService.actionTryCount(email, personnelDivision, "RESET");
        } catch (SQLException | RuntimeException error) {
            String details = "Tipo de error: " + error.getClass().getSimpleName();
            if (error instanceof SQLException sqlError) {
                String state = sqlError.getSQLState();
                if (state != null && state.matches("[A-Za-z0-9]{5}")) {
                    details += ", SQLState: " + state;
                }
                details += ", codigo: " + sqlError.getErrorCode();
            }
            String message = "No se pudo reiniciar el contador de intentos. " + details;
            LOGGER.error("{}", message);
            try {
                log.insertLog("BonosTransporteController", "ResetIntentos", message);
            } catch (SQLException | RuntimeException logError) {
                LOGGER.error("No se pudo registrar el error de reinicio del contador. Tipo de error: {}",
                        logError.getClass().getSimpleName());
            }
        }
    }

    private long crearLote(BonosTransporteInsertDataRequest request, String email) throws SQLException {
        String sql = "SELECT * FROM public.\"BonoTransporteCrearLote\"(?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, request.getPeriod());
            statement.setString(2, request.getSociety());
            statement.setString(3, request.getPersonnelDivision());
            statement.setString(4, email);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("La creacion del lote no devolvio resultados.");
                }
                String lot = result.getString(1);
                if (lot == null) {
                    throw new SQLException("La creacion del lote devolvio un identificador nulo.");
                }
                return Long.parseLong(lot);
            }
        }
    }

    void handleInsertFailure(Exception error, Path filePath, User user, BonosTransporteInsertDataRequest request) {
        if (filePath != null) {
            Boolean deleted = null;
            try {
                deleted = Files.deleteIfExists(filePath);
            } catch (IOException | SecurityException deletionError) {
                error.addSuppressed(deletionError);
                try {
                    log.insertApplicationLog("BonosTransporteController", "Error Critico", "DELETE_FAIL",
                            "No se pudo borrar el archivo.");
                } catch (SQLException | RuntimeException logError) {
                    error.addSuppressed(logError);
                    LOGGER.error("No se pudo registrar el fallo de eliminacion.");
                }
                try {
                    log.notificacionError(deletionError, "BonosTranporte | DELETE_FAIL | CRITICAL");
                } catch (SQLException | IOException | RuntimeException notificationError) {
                    error.addSuppressed(notificationError);
                    LOGGER.error("No se pudo notificar el fallo de eliminacion.");
                }
            }
            if (Boolean.FALSE.equals(deleted)) {
                try {
                    log.insertApplicationLog("BonosTransporteController", "Info", "DEBUG",
                            "El archivo no se encontro para borrar.");
                } catch (SQLException | RuntimeException logError) {
                    error.addSuppressed(logError);
                    LOGGER.error("No se pudo registrar que el archivo no existe.");
                }
            }
        }

        if (user != null && user.getEmail() != null && !user.getEmail().isBlank()) {
            try {
                postgreService.actionTryCount(user.getEmail(), request.getPersonnelDivision(), "INCREMENT");
            } catch (SQLException | RuntimeException countError) {
                error.addSuppressed(countError);
                LOGGER.error("No se pudo incrementar el contador de intentos.");
            }
        } else {
            LOGGER.warn("No se pudo incrementar el contador de intentos: no hay usuario de sesion.");
        }
        try {
            log.insertLog("BonosTransporteController", "InsertInfoBDBonosTranporte",
                    "Ocurrio un error al procesar la solicitud.");
        } catch (SQLException | RuntimeException logError) {
            error.addSuppressed(logError);
            LOGGER.error("No se pudo registrar el error de la solicitud.");
        }
        try {
            log.notificacionError(error, "BonosTranporte");
        } catch (SQLException | IOException | RuntimeException notificationError) {
            error.addSuppressed(notificationError);
            LOGGER.error("No se pudo notificar el error de la solicitud.");
        }
        LOGGER.error("Fallo el procesamiento de insertData.");
    }

    public void bulkInsert(String tableName, Object[][] excelArray, List<BonosTransporteBulkColumnMapping> mappings)
            throws SQLException, IOException {
        Objects.requireNonNull(excelArray, "El arreglo de Excel es obligatorio.");
        Objects.requireNonNull(mappings, "Los mapeos son obligatorios.");
        if (mappings.isEmpty() || mappings.size() > Short.MAX_VALUE) {
            throw new IllegalArgumentException("La cantidad de columnas de COPY no es valida.");
        }
        String columns = mappings.stream()
                .map(mapping -> quoteIdentifier(Objects.requireNonNull(mapping, "El mapeo no puede ser nulo.")
                        .postgreSQLColumn()))
                .collect(Collectors.joining(", "));
        String sql = "COPY " + quoteIdentifier(tableName) + " (" + columns + ") FROM STDIN (FORMAT BINARY)";

        try (Connection connection = dataSource.getConnection()) {
            CopyIn copy = connection.unwrap(PGConnection.class).getCopyAPI().copyIn(sql);
            try {
                copy.writeToCopy(COPY_HEADER, 0, COPY_HEADER.length);
                for (int row = 1; row < excelArray.length; row++) {
                    byte[] data = encodeRow(excelArray[row], row + 1, mappings);
                    copy.writeToCopy(data, 0, data.length);
                }
                byte[] trailer = {(byte) 0xff, (byte) 0xff};
                copy.writeToCopy(trailer, 0, trailer.length);
                copy.endCopy();
            } catch (SQLException | IOException | RuntimeException ex) {
                if (copy.isActive()) {
                    try {
                        copy.cancelCopy();
                    } catch (SQLException cancelException) {
                        ex.addSuppressed(cancelException);
                    }
                }
                throw ex;
            }
        }
    }

    private static byte[] encodeRow(Object[] cells, int excelRow, List<BonosTransporteBulkColumnMapping> mappings)
            throws IOException {
        Objects.requireNonNull(cells, "La fila de Excel no puede ser nula.");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(bytes)) {
            output.writeShort(mappings.size());
            for (int column = 0; column < mappings.size(); column++) {
                BonosTransporteBulkColumnMapping mapping = mappings.get(column);
                Object value;
                if (column == 0) {
                    value = excelRow;
                } else if (mapping.excelColumn() == null || mapping.excelColumn().isEmpty()) {
                    value = mapping.fixedValue();
                } else {
                    int sourceIndex = mapping.excelColumnIndex() == null ? column - 1 : mapping.excelColumnIndex();
                    if (sourceIndex < 0 || sourceIndex >= cells.length) {
                        throw new IllegalArgumentException("La fila de Excel no contiene la columna esperada.");
                    }
                    value = cells[sourceIndex];
                }
                Object converted = convertValue(value, mapping.dataType());
                if (converted == null) {
                    output.writeInt(-1);
                } else {
                    byte[] field = encodeField(converted, mapping.dataType());
                    output.writeInt(field.length);
                    output.write(field);
                }
            }
        }
        return bytes.toByteArray();
    }

    private static byte[] encodeField(Object value, int type) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(bytes)) {
            switch (type) {
                case Types.INTEGER -> output.writeInt((Integer) value);
                case Types.BIGINT -> output.writeLong((Long) value);
                case Types.NUMERIC, Types.DECIMAL -> writeNumeric(output, (BigDecimal) value);
                case Types.DOUBLE -> output.writeDouble((Double) value);
                case Types.BOOLEAN -> output.writeByte((Boolean) value ? 1 : 0);
                case Types.DATE -> output.writeInt(Math.toIntExact(ChronoUnit.DAYS.between(POSTGRES_EPOCH, (LocalDate) value)));
                case Types.CHAR, Types.VARCHAR, Types.LONGVARCHAR ->
                        output.write(((String) value).getBytes(StandardCharsets.UTF_8));
                default -> throw new IllegalArgumentException("Tipo JDBC no soportado para COPY binario: " + type);
            }
        }
        return bytes.toByteArray();
    }

    private static void writeNumeric(DataOutputStream output, BigDecimal value) throws IOException {
        int scale = Math.max(value.scale(), 0);
        if (scale > 16383 || value.precision() - (long) value.scale() > 131072) {
            throw new IllegalArgumentException("El valor numerico excede los limites de PostgreSQL.");
        }
        String plain = value.abs().toPlainString();
        int dot = plain.indexOf('.');
        String integer = dot < 0 ? plain : plain.substring(0, dot);
        String fraction = dot < 0 ? "" : plain.substring(dot + 1);
        integer = "0".repeat((4 - integer.length() % 4) % 4) + integer;
        fraction = fraction + "0".repeat((4 - fraction.length() % 4) % 4);
        List<Integer> digits = new ArrayList<>();
        String groups = integer + fraction;
        for (int i = 0; i < groups.length(); i += 4) {
            digits.add(Integer.parseInt(groups.substring(i, i + 4)));
        }
        int weight = integer.length() / 4 - 1;
        int first = 0;
        while (first < digits.size() && digits.get(first) == 0) {
            first++;
            weight--;
        }
        int last = digits.size();
        while (last > first && digits.get(last - 1) == 0) {
            last--;
        }
        if (first == last) {
            weight = 0;
        }
        if (last - first > Short.MAX_VALUE || weight < Short.MIN_VALUE || weight > Short.MAX_VALUE) {
            throw new IllegalArgumentException("El valor numerico excede los limites de COPY binario.");
        }
        output.writeShort(last - first);
        output.writeShort(weight);
        output.writeShort(value.signum() < 0 ? 0x4000 : 0);
        output.writeShort(scale);
        for (int i = first; i < last; i++) {
            output.writeShort(digits.get(i));
        }
    }

    private static String quoteIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank() || identifier.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("El identificador PostgreSQL no es valido.");
        }
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    static Object convertValue(Object value, int dataType) {
        if (value == null) {
            return null;
        }

        String text = value.toString().strip();
        if (text.isEmpty()) {
            return null;
        }

        return switch (dataType) {
            case Types.INTEGER -> toInteger(value, text);
            case Types.BIGINT -> toLong(value, text);
            case Types.NUMERIC, Types.DECIMAL -> toDecimal(value, text);
            case Types.DOUBLE -> toDouble(value, text);
            case Types.BOOLEAN, Types.BIT -> toBoolean(value, text);
            case Types.DATE -> toDate(value);
            default -> text;
        };
    }

    private static int toInteger(Object value, String text) {
        if (value instanceof Boolean bool) {
            return bool ? 1 : 0;
        }
        if (value instanceof Number) {
            return new BigDecimal(text).setScale(0, RoundingMode.HALF_EVEN).intValueExact();
        }
        return Integer.parseInt(text);
    }

    private static long toLong(Object value, String text) {
        if (value instanceof Boolean bool) {
            return bool ? 1L : 0L;
        }
        if (value instanceof Number) {
            return new BigDecimal(text).setScale(0, RoundingMode.HALF_EVEN).longValueExact();
        }
        return Long.parseLong(text);
    }

    private static BigDecimal toDecimal(Object value, String text) {
        if (value instanceof Boolean bool) {
            return bool ? BigDecimal.ONE : BigDecimal.ZERO;
        }
        return new BigDecimal(text);
    }

    private static double toDouble(Object value, String text) {
        if (value instanceof Boolean bool) {
            return bool ? 1.0 : 0.0;
        }
        return Double.parseDouble(text);
    }

    private static boolean toBoolean(Object value, String text) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.doubleValue() != 0.0;
        }
        if ("true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("false".equalsIgnoreCase(text)) {
            return false;
        }
        throw new IllegalArgumentException("No se pudo convertir el valor a booleano.");
    }

    private static LocalDate toDate(Object value) {
        if (value instanceof LocalDate date) {
            return date;
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate();
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().toLocalDate();
        }
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException("El valor de fecha debe ser una fecha o una cadena.");
        }
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                LocalDate date = LocalDate.parse(text, format);
                if (date.getYear() > 0) {
                    return date;
                }
            } catch (DateTimeParseException ignored) {
                // Intentar el siguiente formato permitido.
            }
        }
        throw new IllegalArgumentException("No se pudo convertir el valor a una fecha valida.");
    }

    private static DateTimeFormatter dateFormat(String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    }
}
