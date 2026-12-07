package com.icmtools.excepciones.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.excepciones.dto.RegistroExcepciones;
import com.icmtools.integrations.application.dto.IcmEmailRequestDto;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import com.icmtools.shared.plantillacorreo.application.services.CorreoAttachmentFactory;

/**
 * Logica de Excepciones. Base replicada de EnfoqueService: la firma de cada metodo
 * sigue el flujo de importacion; las reglas de negocio se definen despues.
 */
@Service
public class ExcepcionesService {

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT));

    private static final DateTimeFormatter JSON_DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss");

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transaccion;
    private final ObjectMapper objectMapper;
    private final RestIcmClient restIcmClient;
    private final CorreoAttachmentFactory attachmentFactory;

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
                              RestIcmClient restIcmClient, CorreoAttachmentFactory attachmentFactory) {
        this.jdbcTemplate = jdbcTemplate;
        this.transaccion = transactionManager;
        this.objectMapper = objectMapper;
        this.restIcmClient = restIcmClient;
        this.attachmentFactory = attachmentFactory;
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

    /** Convierte texto en fecha aceptando dd/MM/yyyy, dd-MM-yyyy o yyyy-MM-dd. */
    public LocalDate parseDate(Object valor) {
        if (valor == null) {
            throw new IllegalArgumentException("El texto de la fecha no puede ser nulo o vacio.");
        }
        if (valor instanceof java.util.Date date) {
            return new java.sql.Date(date.getTime()).toLocalDate();
        }
        String texto = String.valueOf(valor).trim();
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("El texto de la fecha no puede ser nulo o vacio.");
        }
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(texto, format);
            } catch (Exception ignored) {
                // Probar el siguiente formato.
            }
        }
        throw new IllegalArgumentException(
                "No se pudo convertir el texto '" + texto + "' a un valor de fecha valido.");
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
