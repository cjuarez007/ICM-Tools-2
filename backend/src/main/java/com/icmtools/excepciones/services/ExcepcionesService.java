package com.icmtools.excepciones.services;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.backend.appcode.Log;
import com.icmtools.excepciones.dto.ConfiguracionExcepcion;
import com.icmtools.excepciones.dto.RegistroExcepciones;
import com.icmtools.integrations.application.dto.IcmEmailRequestDto;
import com.icmtools.integrations.application.services.IcmTableService;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import com.icmtools.shared.plantillacorreo.application.services.CorreoAttachmentFactory;

/**
 * Logica de Excepciones. Base replicada de EnfoqueService: la firma de cada metodo
 * sigue el flujo de importacion; las reglas de negocio se definen despues.
 */
@Service
public class ExcepcionesService {

    private static final DateTimeFormatter FECHA_TEXTO =
            DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);

    private static final String MENSAJE_FECHA = "El valor en la columna Fecha no es una fecha válida (formato dd/mm/aaaa).";

    private static final int COLUMNA_FECHA = 1;

    private static final DateTimeFormatter JSON_DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss");

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transaccion;
    private final ObjectMapper objectMapper;
    private final RestIcmClient restIcmClient;
    private final CorreoAttachmentFactory attachmentFactory;
    private final Log log;
    private final IcmTableService icmTableService;

    private static final Pattern KEY_PLACEHOLDER = Pattern.compile("@Key1Value@|@Key1Field@");

    private static final String PENDIENTE = "Reglas de negocio de Excepciones pendientes de definir.";

    private static final String SQL_INFORMACION_CORREO = "SELECT \"Lot\" As \"Lote\", "
            + "\"UploadDate\" As \"FechaCarga\", "
            + "\"User\" As \"Usuario\", "
            + "\"Model\" As \"ModeloICM\", "
            + "\"IDSociety\" As \"IDSociety\", "
            + "\"IDPersonalDivision\" As \"IDPersonalDivision\", "
            + "\"Period\" As \"Periodo\", "
            + "\"Payee\" As \"Empleado\", "
            + "\"Date\" As \"Fecha\", "
            + "\"IdWageType\" As \"CCNom\", "
            + "\"Amount\" As \"Valor\", "
            + "\"Reason\" As \"Motivo\", "
            + "\"Status\" As \"Estado\" "
            + "FROM \"ICMToolsExceptionsUploadLog\" WHERE \"Lot\" = ?";

    public ExcepcionesService(JdbcTemplate jdbcTemplate, TransactionTemplate transactionManager, ObjectMapper objectMapper,
                              RestIcmClient restIcmClient, CorreoAttachmentFactory attachmentFactory, Log log,
                              IcmTableService icmTableService) {
        this.jdbcTemplate = jdbcTemplate;
        this.transaccion = transactionManager;
        this.objectMapper = objectMapper;
        this.restIcmClient = restIcmClient;
        this.attachmentFactory = attachmentFactory;
        this.log = log;
        this.icmTableService = icmTableService;
    }

    public List<ConfiguracionExcepcion> listarConfiguracion(String usuario, String modelo,
                                                           String sociedad, String divisionPersonal) {
        String sociedades = icmTableService.getTableAsJson("CatSociety", List.of("IDSociety", "Description"), modelo);
        String divisiones = icmTableService.getTableAsJson(
                "CatPersonalDivision", List.of("IDPersonalDivision", "Description"), modelo);
        String ccNom = icmTableService.getTableAsJson("CatWageType", List.of("IDWageType", "Description"), modelo);
        String funciones = icmTableService.getTableAsJson("CatJobKey", List.of("IDJobKey", "Description"), modelo);
        String plazas = icmTableService.getTableAsJson("CatPlaza", List.of("IDPlaza", "Description"), modelo);
        String distritos = icmTableService.getTableAsJson("CatDistrict", List.of("IDDistrict", "Description"), modelo);

        return jdbcTemplate.query(
                "SELECT * FROM public.spicmtoolsexceptionsconfigurationselect("
                        + "?, ?, ?, ?, ?::json, ?::json, ?::json, ?::json, ?::json, ?::json)",
                (result, rowNum) -> new ConfiguracionExcepcion(
                        result.getString("plaza"), result.getString("district"),
                        result.getString("IDWageType"), result.getString("IDJobKey"),
                        result.getBigDecimal("MaximumValue"), result.getBoolean("Allowsnegative"),
                        result.getBoolean("IsActive")),
                modelo, usuario, sociedad, divisionPersonal, sociedades, divisiones, ccNom, funciones, plazas, distritos);
    }

    /** Historial de cargas del usuario (spicmtoolsexceptionsreporthistory), con los catalogos del modelo como JSON. */
    public List<Map<String, Object>> historialCargas(String usuario, String modelo, String period,
                                                     String society, String personnelDivision) {
        String sociedades = icmTableService.getTableAsJson("CatSociety", List.of("IDSociety", "Description"), modelo);
        String divisiones = icmTableService.getTableAsJson(
                "CatPersonalDivision", List.of("IDPersonalDivision", "Description"), modelo);
        String plazas = icmTableService.getTableAsJson("CatPlaza", List.of("IDPlaza", "Description"), modelo);
        String distritos = icmTableService.getTableAsJson("CatDistrict", List.of("IDDistrict", "Description"), modelo);

        return jdbcTemplate.queryForList(
                "SELECT * FROM public.spicmtoolsexceptionsreporthistory("
                        + "?, ?, ?, ?, ?, ?::json, ?::json, ?::json, ?::json)",
                modelo, usuario, period, society, personnelDivision, plazas, distritos, sociedades, divisiones);
    }

    /** Detalle de un lote del historial (spicmtoolsexceptionsreporthistorydetailsf). */
    public List<Map<String, Object>> detalleHistorial(String usuario, String modelo, long lote) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM public.spicmtoolsexceptionsreporthistorydetailsf(?, ?, ?)",
                modelo, usuario, lote);
    }

    public String procesarExcelExcepciones(Object[][] excelArray) {
        List<RegistroExcepciones> registros = new ArrayList<>();
        for (int row = 1; row < excelArray.length; row++) {
            Object[] cells = excelArray[row];
            if (cells == null || isEmptyRow(cells)) {
                continue;
            }
            String Empleado = asText(cells.length > 0 ? cells[0] : null);
            LocalDate Fecha = parseDate(cells.length > 1 ? cells[1] : null);
            String CCNom = asText(cells.length > 2 ? cells[2] : null);
            float Monto = asFloat(cells.length > 3 ? cells[3] : null);
            String Motivo = asText(cells.length > 4 ? cells[4] : null);
            registros.add(new RegistroExcepciones(Empleado, Fecha.atStartOfDay().format(JSON_DATE), CCNom, Monto, Motivo));
        }
        try {
            return objectMapper.writeValueAsString(registros);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("No se pudo serializar la informacion del Excel.", ex);
        }
    }

    /**
     * Inserta las filas del Excel en ICMToolsExceptionsUploadLog con el mismo Lot,
     * dentro de una transaccion. Devuelve la cantidad de filas insertadas.
     */
    public int insertarRegistros(String usuario, String modelo, String society, String personnelDivision,
                                 String period, Object[][] excelArray) {
        List<Object[]> filas = new ArrayList<>();
        for (int row = 1; row < excelArray.length; row++) {
            Object[] cells = excelArray[row];
            if (cells == null || isEmptyRow(cells)) {
                continue;
            }
            filas.add(new Object[] {
                    asText(cells.length > 0 ? cells[0] : null),
                    java.sql.Date.valueOf(parseDate(cells.length > 1 ? cells[1] : null)),
                    asText(cells.length > 2 ? cells[2] : null),
                    parseMonto(cells.length > 3 ? cells[3] : null),
                    asText(cells.length > 4 ? cells[4] : null)
            });
        }
        if (filas.isEmpty()) {
            return 0;
        }
        return transaccion.execute(status -> {
            long lot = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(\"Lot\"), 0) + 1 FROM \"ICMToolsExceptionsUploadLog\"", Long.class);
            List<Object[]> lote = new ArrayList<>(filas.size());
            for (Object[] fila : filas) {
                lote.add(new Object[] {
                        lot, usuario, modelo, society, personnelDivision, period,
                        fila[0], fila[1], fila[2], fila[3], fila[4], "IMPORTADO"
                });
            }
            jdbcTemplate.batchUpdate(
                    "INSERT INTO \"ICMToolsExceptionsUploadLog\" (\"Lot\", \"User\", \"Model\", \"IDSociety\", "
                            + "\"IDPersonalDivision\", \"Period\", \"Payee\", \"Date\", \"IdWageType\", \"Amount\", "
                            + "\"Reason\", \"Status\") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    lote);
            return lote.size();
        });
    }

    public int ejecutarValidaciones(String usuario, String modelo, LocalDateTime fechaHora,
                                    String society, String personnelDivision, String fileDataJson) {
        throw new UnsupportedOperationException(PENDIENTE);
    }

    public int ejecutarValidaciones2(String usuario, String modelo, LocalDateTime fechaHora,
                                    String society, String personnelDivision, String fileDataJson) {
        throw new UnsupportedOperationException(PENDIENTE);
    }

    /** Filas rechazadas por la validacion en base para el usuario y modelo indicados. */
    public List<Map<String, Object>> registrosInvalidos(String usuario, String modelo) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM public.spICMToolsExceptionsUploadLogValidate(?, ?)", usuario, modelo);
    }

    /** Transfiere los registros validados de la bitacora de carga a la tabla final. */
    public void transferirRegistros(String usuario, String modelo) {
        jdbcTemplate.update("CALL public.\"spICMToolsExceptionsUploadLogTransfer\"(?, ?)", modelo, usuario);
    }

    /** Ultimo lote cargado en la bitacora (MAX(Lot)); 0 si no hay registros. */
    public long ultimoLote() {
        Long lote = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(\"Lot\"), 0) FROM \"ICMToolsExceptionsUploadLog\"", Long.class);
        return lote == null ? 0 : lote;
    }

    /** Cuerpo del correo de confirmacion (ICMToolsReports, ReportID = 1). */
    public String cuerpoCorreo() {
        List<String> cuerpos = jdbcTemplate.queryForList(
                "SELECT Body FROM ICMToolsReports WHERE ReportID = 1", String.class);
        return cuerpos.isEmpty() || cuerpos.get(0) == null ? "" : cuerpos.get(0);
    }

    /** Filas del lote con los nombres de columna del reporte de confirmacion. Valida que el lote exista. */
    public List<Map<String, Object>> informacionCorreo(long lot) {
        if (lot <= 0) {
            throw new IllegalArgumentException("Lote Invalido");
        }
        Long existentes = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM \"ICMToolsExceptionsUploadLog\" WHERE \"Lot\" = ?", Long.class, lot);
        if (existentes == null || existentes == 0) {
            throw new IllegalArgumentException("Lote no encontrado.");
        }
        return jdbcTemplate.queryForList(SQL_INFORMACION_CORREO, lot);
    }

    /** Cuenta o modifica los intentos de carga del usuario (fn_icmtools_manage_upload_attempts). */
    public int actionTryCount(String user, String key, String action) {
        Integer intentos = jdbcTemplate.queryForObject(
                "SELECT attempts FROM public.fn_icmtools_manage_upload_attempts(?, ?, ?)",
                Integer.class, user, key, action);
        return intentos == null ? 0 : intentos;
    }

    /** Reinicia todos los contadores de intentos. */
    public void actionResetAll() {
        jdbcTemplate.execute("CALL public.\"ResetAll\"()");
    }

    /**
     * Aborta una carga utilizando la configuracion de la pantalla en PostgreSQL.
     * Los errores se registran y notifican, y se propagan al llamador.
     *
     * @throws IllegalStateException si la pantalla no tiene una tabla configurada
     */
    public void abortLoad(String user, String screen) {
        try {
            ScreenConfig config = jdbcTemplate.query("SELECT * FROM \"GetScreenMap\"(?)",
                    (result, rowNum) -> readScreenConfig(result), screen).stream().findFirst().orElse(null);

            if (config == null || config.table.isBlank()) {
                String message = "La Pantalla " + screen + " no esta mapeada en ExcepcionesService.";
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
            jdbcTemplate.update("CALL public.\"AbortLoad\"(?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    config.table, config.key1Field, user, config.key2Field, key2Query,
                    config.statusField, config.statusValue, config.messageField, config.messageValue);
        } catch (RuntimeException error) {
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
        String table;
        String key1Field;
        String key1Value;
        String key2Field;
        String key2Value;
        String statusField;
        String statusValue;
        String messageField;
        String messageValue;
    }

    /** Envia el correo de confirmacion del lote con el Excel adjunto. */
    public void enviarCorreoLote(String destinatario, long lot, String cuerpo, String archivoXlsx, String model) {
        IcmEmailRequestDto payload = new IcmEmailRequestDto(
                List.of(destinatario),
                List.of(),
                List.of(),
                "ICMTools - (Excepciones) Confirmación de carga lote " + lot,
                cuerpo,
                attachmentFactory.crear(archivoXlsx),
                true);
        restIcmClient.sendMail(payload, model);
    }

    /**
     * Lee el Excel de Excepciones. Las celdas de fecha con formato de fecha se conservan como numero serial
     * para no depender del formato regional con que POI las muestra como texto. Mismas reglas de filas que
     * FileService.getExcelArray: se omiten filas vacias y duplicados.
     */
    public Object[][] leerExcel(Path archivo) throws IOException {
        List<Object[]> filas = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(archivo.toFile())) {
            if (workbook.getNumberOfSheets() == 0) {
                return null;
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            int columnas = 0;
            for (Row row : sheet) {
                columnas = Math.max(columnas, row.getLastCellNum());
            }
            for (Row row : sheet) {
                Object[] valores = new Object[Math.max(columnas, 5)];
                boolean tieneValor = false;
                for (int columna = 0; columna < valores.length; columna++) {
                    Cell celda = row.getCell(columna);
                    Object valor = esFechaNumerica(celda, columna)
                            ? (Object) celda.getNumericCellValue()
                            : formatter.formatCellValue(celda);
                    valores[columna] = valor == null ? "" : valor;
                    if (!String.valueOf(valores[columna]).isBlank()) {
                        tieneValor = true;
                    }
                }
                if (tieneValor) {
                    filas.add(valores);
                }
            }
        }
        return eliminarDuplicados(filas);
    }

    private static boolean esFechaNumerica(Cell celda, int columna) {
        return columna == COLUMNA_FECHA && celda != null
                && celda.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(celda);
    }

    private static Object[][] eliminarDuplicados(List<Object[]> filas) {
        Map<String, Object[]> unicas = new LinkedHashMap<>();
        for (Object[] fila : filas) {
            unicas.putIfAbsent(Arrays.toString(fila), fila);
        }
        return unicas.values().toArray(Object[][]::new);
    }

    /**
     * Convierte la celda de fecha en LocalDate: acepta el numero serial de Excel o texto dd/MM/uuuu estricto.
     *
     * @throws IllegalArgumentException si el valor no es una fecha valida
     */
    public LocalDate parseDate(Object valor) {
        if (valor instanceof Number numero) {
            Date fecha = DateUtil.getJavaDate(numero.doubleValue());
            if (fecha == null) {
                throw new IllegalArgumentException(MENSAJE_FECHA);
            }
            return fecha.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }
        try {
            return LocalDate.parse(valor == null ? "" : String.valueOf(valor).trim(), FECHA_TEXTO);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(MENSAJE_FECHA, ex);
        }
    }

    private BigDecimal parseMonto(Object valor) {
        try {
            return new BigDecimal(String.valueOf(valor).trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("El valor en la columna Monto no es un número decimal válido.", ex);
        }
    }

    private String asText(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private float asFloat(Object value) {
        if (value == null) {
            return 0;
        }
        try {
            return Float.parseFloat(String.valueOf(value));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("No se pudo convertir el valor '" + value + "' a un numero valido.", ex);
        }
    }

    private boolean isEmptyRow(Object[] cells) {
        for (Object cell : cells) {
            if (cell != null && !String.valueOf(cell).isBlank()) {
                return false;
            }
        }
        return true;
    }
}
