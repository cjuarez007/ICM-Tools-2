package com.icmtools.backend.api;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.icmtools.backend.api.ExcepcionesController.ExcepcionesIntegraciones.FalloIntegracion;
import com.icmtools.backend.api.ExcepcionesController.ExcepcionesIntegraciones.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static com.icmtools.backend.api.ExcepcionesController.ExcepcionesIntegraciones.AccionIntentos.GET;
import static com.icmtools.backend.api.ExcepcionesController.ExcepcionesIntegraciones.AccionIntentos.INCREMENT;
import static com.icmtools.backend.api.ExcepcionesController.ExcepcionesIntegraciones.AccionIntentos.RESET;
import static java.sql.Types.BIGINT;
import static java.sql.Types.VARCHAR;

@RestController
@RequestMapping("/api")
public class ExcepcionesController {
    private static final Logger LOG = LoggerFactory.getLogger(ExcepcionesController.class);
    private static final String MODULO = "Excepciones";
    private static final String LOTE_SESION = "Excepciones.Lote";
    private static final String UPLOAD_LOG = "\"ICMToolsExceptionsUploadLog\"";
    private static final String HIDDEN = " style='display: none;'";
    private static final String CENTER = " class='text-center'";
    private static final List<DateTimeFormatter> FORMATOS_FECHA = List.of(
            "dd/MM/uuuu", "dd-MM-uuuu", "uuuu-MM-dd", "uuuu/MM/dd").stream()
            .map(formato -> DateTimeFormatter.ofPattern(formato, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT))
            .toList();

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaccion;
    private final Optional<ExcepcionesIntegraciones> integraciones;
    private final int limiteIntentos;

    public ExcepcionesController(JdbcTemplate jdbc, PlatformTransactionManager transactionManager,
                                 Optional<ExcepcionesIntegraciones> integraciones,
                                 @Value("${icmtools.excepciones.attempt-limit:3}") int limiteIntentos) {
        this.jdbc = jdbc;
        this.transaccion = new TransactionTemplate(transactionManager);
        this.integraciones = integraciones;
        this.limiteIntentos = limiteIntentos;
    }

    @GetMapping("/Excepciones")
    public Map<String, Object> health() {
        return Map.of(
                "Module", "Exceptions",
                "application", "ICMToolsBackend",
                "java", System.getProperty("java.version")
        );
    }

    // Compatibilidad con el endpoint legado, que no consulta catalogos.
    @PostMapping("/excepciones/validacatalogo")
    public Map<String, Boolean> validaCatalogos() {
        return Map.of("d", true);
    }

    @PostMapping("/excepciones/configuracion/exceptionconfig")
    public Map<String, Object> listExceptionsConfiguration(@RequestBody ConfigRequest datos, HttpServletRequest request) {
        Usuario usuario = usuario(request);
        String modelo = usuario.modeloIcm();

        //Estos son los "json" que se enviarán al procedimiento almacenado
        String catSociedad = catalogo(modelo, "CatSociety", "IDSociety");
        String catDivision = catalogo(modelo, "CatPersonalDivision", "IDPersonalDivision");
        String catNomina = catalogo(modelo, "CatWageType", "IDWageType");
        String catFuncion = catalogo(modelo, "CatJobKey", "IDJobKey");
        String catPlaza = catalogo(modelo, "CatPlaza", "IDPlaza");
        String catDistrito = catalogo(modelo, "CatDistrict", "IDDistrict");
        var filas = jdbc.queryForList("""
                SELECT * FROM public.spicmtoolsexceptionsconfigurationselect(
                    ?, ?, ?, ?, CAST(? AS json), CAST(? AS json), CAST(? AS json),
                    CAST(? AS json), CAST(? AS json), CAST(? AS json))
                """, new Object[]{modelo, usuario.correo(), datos.society(), datos.personnelDivision(),
                catSociedad, catDivision, catNomina, catFuncion, catPlaza, catDistrito},
                new int[]{VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR});
    
        //Adaptar para devolver la respuesta en el formato esperado por el frontend legado
        return respuesta(filas.isEmpty() ? false : tablaConfiguracion(filas));
    }

    @PostMapping("/excepciones/SelectExceptionsHistory")
    public Map<String, Object> selectExceptionsHistory(@RequestBody HistorialRequest datos, HttpServletRequest request) {
        Usuario usuario = usuario(request);
        String modelo = usuario.modeloIcm();

        //Estos son los "json" que se enviarán al procedimiento almacenado
        String sociedad = catalogo(modelo, "CatSociety", "IDSociety");
        String division = catalogo(modelo, "CatPersonalDivision", "IDPersonalDivision");
        String plaza = catalogo(modelo, "CatPlaza", "IDPlaza");
        String distrito = catalogo(modelo, "CatDistrict", "IDDistrict");
        var filas = jdbc.queryForList("""
                SELECT * FROM public.spicmtoolsexceptionsreporthistory(
                    ?, ?, ?, ?, ?, CAST(? AS json), CAST(? AS json), CAST(? AS json), CAST(? AS json))
                """, new Object[]{modelo, usuario.correo(), datos.period(), datos.society(),
                datos.personnelDivision(), plaza, distrito, sociedad, division},
                new int[]{VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR, VARCHAR});
        
        //Adaptar para devolver la respuesta en el formato esperado por el frontend legado
        return respuesta(filas.isEmpty() ? false : tablaHistorial(filas));
    }

    @PostMapping("/excepciones/SelectExceptionsHistoryDetails")
    public Map<String, Object> selectExceptionsHistoryDetails(@RequestBody DetalleRequest datos,
                                                               HttpServletRequest request) {
        Usuario usuario = usuario(request);
        long lote;
        try {
            lote = Long.parseLong(datos.lotData() == null ? "" : datos.lotData().strip());
        } catch (NumberFormatException e) {
            throw solicitudInvalida("LotData invalido");
        }
        var filas = jdbc.queryForList("SELECT * FROM public.spICMToolsExceptionsReportHistoryDetailsf(?, ?, ?)",
                new Object[]{usuario.modeloIcm(), usuario.correo(), lote}, new int[]{VARCHAR, VARCHAR, BIGINT});
        
        //Adaptar para devolver la respuesta en el formato esperado por el frontend legado
        return respuesta(filas.isEmpty() ? false : tablaDetalle(filas, false));
    }

    @PostMapping("/excepciones/InsertInfoBD")
    public Map<String, Object> insertInfoBD(@RequestBody ImportarRequest datos, HttpServletRequest request) {
        exigirCsrf(request);
        Usuario usuario = usuario(request);
        var servicios = integraciones.orElseThrow();
        String division = "";
        var sesion = request.getSession();
        sesion.removeAttribute(LOTE_SESION);
        try {
            String periodo = servicios.sanitizarTexto(datos.period());
            String sociedad = servicios.sanitizarTexto(datos.society());
            if (datos.personnelDivision() != null && !datos.personnelDivision().isBlank()) {
                division = servicios.sanitizarTexto(datos.personnelDivision());
            }
            var archivo = servicios.leerExcel(usuario, datos.fileType(), datos.extension());
            if (archivo.isEmpty() || archivo.get().filas().isEmpty()) {
                return respuesta(false);
            }
            sesion.setAttribute("Periodo", periodo);
            sesion.setAttribute("Sociedad", sociedad);
            sesion.setAttribute("DivisionPersonal", division);
            if (servicios.intentos(usuario.correo(), division, GET) >= limiteIntentos) {
                servicios.eliminarExcel(usuario, datos.fileType(), datos.extension());
                throw solicitudInvalida("LIMIT_EXCEED");
            }
            List<FilaExcel> filas = archivo.get().filas().stream().map(ExcepcionesController::filaExcel).toList();
            
            //Se unifica el obtener el lote con la importación de los datos
            long lote = importar(usuario, sociedad, division, periodo, filas);
            sesion.setAttribute(LOTE_SESION, lote);

            //Adaptar para devolver la respuesta en el formato esperado por el frontend legado
            return Map.of("d", true, "f", archivo.get().referencia());
        } catch (DataAccessException | FalloIntegracion | ExcelInvalido e) {
            gestionarFallo(() -> servicios.eliminarExcel(usuario, datos.fileType(), datos.extension()));
            registrarIntentoFallido(usuario, division, false);
            throw e;
        }
    }

    @PostMapping("/excepciones/ValidateInfoICM")
    public Map<String, Object> validateInfoICM(@RequestBody DivisionRequest datos, HttpServletRequest request) {
        Usuario usuario = usuario(request);
        exigirCsrf(request);
        try {
            var filas = jdbc.queryForList("SELECT * FROM public.spICMToolsExceptionsUploadLogValidate(?, ?)",
                    new Object[]{usuario.correo(), usuario.modeloIcm()}, new int[]{VARCHAR, VARCHAR});
            return respuesta(filas.isEmpty() ? true : tablaDetalle(filas, true));
        } catch (DataAccessException e) {
            registrarIntentoFallido(usuario, divisionSegura(datos.personnelDivision()), true);
            throw e;
        }
    }

    @PostMapping("/excepciones/InsertExceptions")
    public Map<String, Object> insertExceptions(@RequestBody DivisionRequest datos, HttpServletRequest request) {
        Usuario usuario = usuario(request);
        exigirCsrf(request);
        try {
            jdbc.update("CALL public.\"spICMToolsExceptionsUploadLogTransfer\"(?, ?)",
                    new Object[]{usuario.modeloIcm(), usuario.correo()}, new int[]{VARCHAR, VARCHAR});
            return respuesta(true);
        } catch (DataAccessException e) {
            registrarIntentoFallido(usuario, divisionSegura(datos.personnelDivision()), true);
            throw e;
        }
    }

    @PostMapping("/excepciones/ConfirmExceptions")
    public Map<String, Object> confirmExceptions(@RequestBody DivisionRequest datos, HttpServletRequest request) {
        Usuario usuario = usuario(request);
        exigirCsrf(request);
        var servicios = integraciones.orElseThrow();
        var sesion = request.getSession(false);
        // No usar MAX global: el lote debe ser el importado por esta sesion y pertenecer al usuario.
        if (sesion == null || !(sesion.getAttribute(LOTE_SESION) instanceof Long lote) || lote <= 0) {
            throw solicitudInvalida("Lote invalido");
        }
        String division = divisionSegura(datos.personnelDivision());
        try {
            String cuerpo = jdbc.queryForObject("SELECT Body FROM ICMToolsReports WHERE ReportID = 1", String.class);
            var filas = jdbc.queryForList("""
                    SELECT "Lot" AS "Lote", "UploadDate" AS "FechaCarga", "User" AS "Usuario",
                           "Model" AS "ModeloICM", "IDSociety", "IDPersonalDivision", "Period" AS "Periodo",
                           "Payee" AS "Empleado", "Date" AS "Fecha", "IdWageType" AS "CCNom",
                           "Amount" AS "Valor", "Reason" AS "Motivo", "Status" AS "Estado"
                    FROM "ICMToolsExceptionsUploadLog" WHERE "Lot" = ? AND "User" = ? AND "Model" = ?
                    """, new Object[]{lote, usuario.correo(), usuario.modeloIcm()}, new int[]{BIGINT, VARCHAR, VARCHAR});
            if (filas.isEmpty()) {
                throw solicitudInvalida("Lote no encontrado");
            }
            servicios.enviarSftp(usuario, lote);
            servicios.enviarCorreo(usuario, "ICMTools - (Excepciones) Confirmaci\u00f3n de carga lote " + lote, cuerpo, filas);
            servicios.intentos(usuario.correo(), division, RESET);
            sesion.removeAttribute(LOTE_SESION);
            return respuesta(true);
        } catch (DataAccessException | FalloIntegracion e) {
            registrarIntentoFallido(usuario, division, false);
            throw e;
        }
    }

    private long importar(Usuario usuario, String sociedad, String division, String periodo, List<FilaExcel> filas) {
        return transaccion.execute(estado -> {
            // Serializa la asignacion MAX + 1 mientras no exista una secuencia para los lotes.
            jdbc.execute("LOCK TABLE " + UPLOAD_LOG + " IN SHARE ROW EXCLUSIVE MODE");
            long lote = jdbc.queryForObject("SELECT COALESCE(MAX(\"Lot\"), 0) + 1 FROM " + UPLOAD_LOG, Long.class);
            jdbc.batchUpdate("""
                    INSERT INTO "ICMToolsExceptionsUploadLog"
                        ("Lot", "User", "Model", "IDSociety", "IDPersonalDivision", "Period",
                         "Payee", "Date", "IdWageType", "Amount", "Reason", "Status")
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, filas, 500, (ps, fila) -> {
                ps.setLong(1, lote);
                ps.setString(2, usuario.correo());
                ps.setString(3, usuario.modeloIcm());
                ps.setString(4, sociedad);
                ps.setString(5, division);
                ps.setString(6, periodo);
                ps.setString(7, fila.empleado());
                ps.setDate(8, Date.valueOf(fila.fecha()));
                ps.setString(9, fila.concepto());
                ps.setBigDecimal(10, fila.monto());
                ps.setString(11, fila.motivo());
                ps.setString(12, "IMPORTADO");
            });
            return lote;
        });
    }

    private Usuario usuario(HttpServletRequest request) {
        return integraciones.flatMap(servicios -> servicios.usuarioAutenticado(request))
                .filter(usuario -> usuario.correo() != null && !usuario.correo().isBlank()
                        && usuario.modelo() != null && !usuario.modelo().isBlank())
                .orElseThrow(() -> solicitudInvalida("Session Expired or User Not Authenticated"));
    }

    private void exigirCsrf(HttpServletRequest request) {
        if (integraciones.isEmpty() || !integraciones.get().csrfValido(request)) {
            LOG.warn("Solicitud de excepciones rechazada por CSRF");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    private String catalogo(String modelo, String tabla, String identificador) {
        return integraciones.orElseThrow().catalogoJson(modelo, tabla, List.of(identificador, "Description"));
    }

    private void registrarIntentoFallido(Usuario usuario, String division, boolean abortar) {
        var servicios = integraciones.orElseThrow();
        gestionarFallo(() -> servicios.intentos(usuario.correo(), division, INCREMENT));
        if (abortar) {
            gestionarFallo(() -> servicios.abortarCarga(usuario.correo(), MODULO));
        }
    }

    private static void gestionarFallo(Runnable accion) {
        try {
            accion.run();
        } catch (FalloIntegracion | DataAccessException e) {
            LOG.error("No se pudo completar la limpieza de una carga fallida: {}", e.getClass().getSimpleName());
        }
    }

    @ExceptionHandler({DataAccessException.class, FalloIntegracion.class})
    ResponseEntity<Map<String, String>> errorDeOperacion(RuntimeException e) {
        // TODO: Conectar las notificaciones de Log sin exponer datos de nomina ni parametros.
        LOG.error("Fallo en el modulo de excepciones: {}", e.getClass().getSimpleName());
        return ResponseEntity.internalServerError().body(Map.of("Message", "Error en el modulo de excepciones"));
    }

    @ExceptionHandler(ExcelInvalido.class)
    ResponseEntity<Map<String, String>> excelInvalido() {
        LOG.warn("Se rechazo un Excel de excepciones con filas invalidas");
        return ResponseEntity.badRequest().body(Map.of("Message", "El Excel contiene filas invalidas"));
    }

    @ExceptionHandler(SolicitudInvalida.class)
    ResponseEntity<Map<String, String>> solicitudInvalida(SolicitudInvalida e) {
        return ResponseEntity.badRequest().body(Map.of("Message", e.getMessage()));
    }

    private static SolicitudInvalida solicitudInvalida(String motivo) {
        LOG.warn("Solicitud de excepciones rechazada: {}", motivo);
        return new SolicitudInvalida(motivo);
    }

    private static Map<String, Object> respuesta(Object dato) {
        return Map.of("d", dato);
    }

    private static String divisionSegura(String division) {
        return (division == null || division.isBlank() ? "C000" : division).replaceAll("[^a-zA-Z0-9\\s_-]", "");
    }

    private static FilaExcel filaExcel(List<String> fila) {
        if (fila.size() != 5 || fila.stream().anyMatch(celda -> celda == null)) {
            throw new ExcelInvalido();
        }
        try {
            return new FilaExcel(fila.get(0), fechaExcel(fila.get(1)), fila.get(2),
                    new BigDecimal(fila.get(3)), fila.get(4));
        } catch (NumberFormatException e) {
            throw new ExcelInvalido();
        }
    }

    private static LocalDate fechaExcel(String fecha) {
        for (var formato : FORMATOS_FECHA) {
            try {
                return LocalDate.parse(fecha, formato);
            } catch (DateTimeParseException e) {
                // Intentar el siguiente formato del Excel legado.
            }
        }
        throw new ExcelInvalido();
    }

    private static String tablaConfiguracion(List<Map<String, Object>> filas) {
        var tabla = tabla("Table", " style='width:100%;'",
                th("Sociedad", HIDDEN) + th("Division", HIDDEN) + th("CCNom", "") + th("Funci\u00f3n", "")
                        + th("Monto m\u00e1ximo", "") + th("Permite negativo", "") + th("Activo", ""));
        for (var fila : filas) {
            tabla.append("<tr>").append(td(fila, "plaza", HIDDEN)).append(td(fila, "district", HIDDEN))
                    .append(td(fila, "IDWageType", "")).append(td(fila, "IDJobKey", ""))
                    .append("<td>$ ").append(escape(fila.get("MaximumValue"))).append("</td>")
                    .append(bandera(fila.get("Allowsnegative"))).append(bandera(fila.get("IsActive")))
                    .append("</tr>");
        }
        return cerrar(tabla);
    }

    private static String tablaHistorial(List<Map<String, Object>> filas) {
        var tabla = tabla("Table", "", th("Lote", "") + th("Fecha", "") + th("Usuario", "") + th("Periodo", "")
                + th("Estado", CENTER) + th("Opciones", CENTER));
        for (var fila : filas) {
            String estado = escape(fila.get("status"));
            String icono = switch (estado) {
                case "IMPORTADO" -> "fa-upload fa-fw";
                case "CARGADO" -> "fa-share-square";
                case "PROCESADO" -> "fa-lock-open fa-fw";
                case "ENVIANDO" -> "fa-paper-plane fa-fw";
                case "ENVIADO A SAP", "CANCELADO" -> "fa-lock fa-fw";
                case "REEMPLAZADO" -> "fa-exchange-alt fa-fw";
                default -> "";
            };
            // El tooltip interpreta HTML despues de que el navegador decodifica el atributo.
            String titulo = escape(estado + "<br><small>" + escape(fila.get("fecha")) + "</small>");
            tabla.append("<tr>").append(td(fila, "lot", "")).append(td(fila, "uploaddate", ""))
                    .append(td(fila, "usuario", "")).append(td(fila, "Period", ""))
                    .append("<td").append(CENTER).append("><span class='text primary' data-toggle='tooltip'")
                    .append(" data-placement='left' data-html='true' title='").append(titulo).append("'>");
            if (!icono.isEmpty()) {
                tabla.append("<i class='fas ").append(icono).append("'></i>");
            }
            tabla.append("</span></td><td></td></tr>");
        }
        return cerrar(tabla);
    }

    private static String tablaDetalle(List<Map<String, Object>> filas, boolean rechazos) {
        var tabla = tabla(rechazos ? "Table" : "DetailsTable", "",
                th("Empleado", "") + th("Fecha", "") + th("CCNom", "") + th("Monto", "") + th("Motivo", "")
                        + (rechazos ? th("Rechazo", "") : ""));
        for (var fila : filas) {
            tabla.append("<tr>").append(td(fila, "payee", "")).append(td(fila, "fecha", ""))
                    .append(td(fila, "idwagetype", "")).append(td(fila, "amount", "")).append(td(fila, "reason", ""));
            if (rechazos) {
                tabla.append(td(fila, "RejectionReason", ""));
            }
            tabla.append("</tr>");
        }
        return cerrar(tabla);
    }

    private static StringBuilder tabla(String id, String atributos, String encabezado) {
        return new StringBuilder("<table id='").append(id).append("' class='table table-sm table-hover'")
                .append(atributos).append("><thead><tr>").append(encabezado).append("</tr></thead><tbody>");
    }

    private static String cerrar(StringBuilder tabla) {
        return tabla.append("</tbody></table>").toString();
    }

    private static String th(String texto, String atributos) {
        return "<th" + atributos + ">" + texto + "</th>";
    }

    private static String td(Map<String, Object> fila, String columna, String atributos) {
        return "<td" + atributos + ">" + escape(fila.get(columna)) + "</td>";
    }

    private static String bandera(Object valor) {
        boolean activa = Boolean.TRUE.equals(valor) || "1".equals(valor) || "t".equals(valor);
        return "<td><span" + HIDDEN + ">" + (valor == null ? "" : activa ? "1" : "0")
                + "</span><i class='fas fa-flag text-" + (activa ? "success" : "danger") + "'></i></td>";
    }

    private static String escape(Object valor) {
        return valor == null ? "" : HtmlUtils.htmlEscape(valor.toString(), "UTF-8");
    }

    private record FilaExcel(String empleado, LocalDate fecha, String concepto, BigDecimal monto, String motivo) {}

    private static final class ExcelInvalido extends RuntimeException {}

    private static final class SolicitudInvalida extends RuntimeException {
        private SolicitudInvalida(String motivo) {
            super(motivo);
        }
    }

    public record ConfigRequest(@JsonAlias("Society") String society,
                                @JsonAlias("PersonnelDivision") String personnelDivision) {}

    public record HistorialRequest(@JsonAlias("Society") String society,
                                   @JsonAlias("PersonnelDivision") String personnelDivision,
                                   @JsonAlias("Period") String period) {}

    public record DetalleRequest(@JsonAlias("LotData") String lotData) {}

    public record DivisionRequest(@JsonAlias("PersonnelDivision") String personnelDivision) {}

    public record ImportarRequest(@JsonAlias("Society") String society,
                                  @JsonAlias("PersonnelDivision") String personnelDivision,
                                  @JsonAlias("Period") String period,
                                  @JsonAlias("FileType") String fileType,
                                  @JsonAlias("Extension") String extension) {}

    public interface ExcepcionesIntegraciones {
        // TODO: Resolver correo y modelo desde la autenticacion del servidor, nunca desde el JSON.
        Optional<Usuario> usuarioAutenticado(HttpServletRequest request);

        // TODO: Conectar la proteccion CSRF, incluido X-XSRF-Token para el cliente legado.
        boolean csrfValido(HttpServletRequest request);

        // TODO: Adaptar WebServiceICMGeneral.ConsultaICMAPIQuery y serializar el resultado como JSON.
        String catalogoJson(String modelo, String tabla, List<String> columnas);

        // TODO: Conectar Sanitizacion y FileController. Validar tipo/extension y confinar el archivo
        // al directorio de carga del usuario. No devolver rutas fisicas al cliente.
        String sanitizarTexto(String texto);

        Optional<ArchivoExcel> leerExcel(Usuario usuario, String tipo, String extension);

        void eliminarExcel(Usuario usuario, String tipo, String extension);

        // TODO: Conectar ActionTryCount y AbortLoad de PostgreService.
        int intentos(String correo, String division, AccionIntentos accion);

        void abortarCarga(String correo, String modulo);

        // TODO: Conectar PGP/SFTP, generacion del XLSX y correo. Hacer idempotente el envio por lote.
        void enviarSftp(Usuario usuario, long lote);

        void enviarCorreo(Usuario usuario, String asunto, String cuerpo, List<Map<String, Object>> filas);

        record Usuario(String correo, String modelo) {
            String modeloIcm() {
                return "DEBUG".equals(modelo) ? "femcoepqa" : modelo;
            }
        }

        // Filas sin encabezado: empleado, fecha, CCNom, monto decimal normalizado, motivo.
        record ArchivoExcel(String referencia, List<List<String>> filas) {}

        enum AccionIntentos { GET, INCREMENT, RESET }

        class FalloIntegracion extends RuntimeException {
            public FalloIntegracion(String mensaje, Throwable causa) {
                super(mensaje, causa);
            }
        }
    }
}
