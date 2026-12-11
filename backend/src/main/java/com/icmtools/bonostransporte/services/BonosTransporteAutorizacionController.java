package com.icmtools.bonostransporte.services;

import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.bonostransporte.dto.BonosTransporteAutorizarPeriodoRequest;
import com.icmtools.bonostransporte.dto.BonosTransporteRechazarLoteRequest;
import com.icmtools.bonostransporte.dto.BonosTransporteRechazarRegistroRequest;
import com.icmtools.shared.plantillacorreo.application.services.EnvioCorreoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapperResultSetExtractor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/bonotransporteautorizacion")
public class BonosTransporteAutorizacionController {

    private static final Logger LOGGER = LoggerFactory.getLogger(BonosTransporteAutorizacionController.class);
    private static final List<String> CAMPOS_CORREO_RECHAZO = List.of(
            "LoteId", "Periodo", "Sociedad", "UsuarioCarga", "FechaCarga",
            "FechaEstatus", "UsuarioEstatus", "ComentariosEstatus");
    private static final List<String> CAMPOS_CORREO_RECHAZO_REGISTRO = List.of(
            "LoteId", "Empleado", "Nombre", "CCNom", "DivisionPersonal", "Tienda", "Mensaje");
    private static final DateTimeFormatter FECHA_CORREO =
            DateTimeFormatter.ofPattern("dd/MM/uuuu hh:mm a", Locale.US);

    private final ObjectProvider<EnvioPGPClass> envios;
    private final JdbcTemplate jdbcTemplate;
    private final EnvioCorreoService envioCorreoService;
    private final Log log;

    public BonosTransporteAutorizacionController(ObjectProvider<EnvioPGPClass> envios, JdbcTemplate jdbcTemplate,
            EnvioCorreoService envioCorreoService, @Lazy Log log) {
        this.envios = envios;
        this.jdbcTemplate = jdbcTemplate;
        this.envioCorreoService = envioCorreoService;
        this.log = log;
    }

    @GetMapping("/access")
    public ResponseEntity<Map<String, Object>> access(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (!(sessionUser instanceof User user) || user.getEmail() == null || user.getEmail().isBlank()) {
            LOGGER.warn("No se pudo acceder a autorizacion de bonos de transporte: no hay usuario de sesion con correo.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }
        try {
            boolean tienePermiso = tienePermisoAutorizacion(user.getEmail());
            if (tienePermiso) {
                log.insertLog("BonoTransporteAutorizacion", "ACCESO", "Acceso a Autorizacion de Bonos de Transporte");
            }
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(Map.of("tienePermiso", tienePermiso));
        } catch (SQLException | DataAccessException | IllegalStateException ex) {
            return errorConsulta("Acceso", ex);
        }
    }

    private boolean tienePermisoAutorizacion(String email) {
        Boolean permiso = jdbcTemplate.queryForObject(
                "SELECT public.\"ICMToolsPermissionActionExists\"(?, ?, ?)",
                Boolean.class, email, 4L, "AUTORIZACION");
        if (permiso == null) {
            throw new IllegalStateException("La consulta de permisos no devolvio un resultado valido.");
        }
        return permiso;
    }

    @GetMapping("/obtenerResumen")
    public ResponseEntity<Map<String, Object>> obtenerResumen(
            @RequestParam(name = "Period", required = false) String period, HttpServletRequest request) {
        return consultarParaAutorizacion(request, period, "BonoTransporteObtenerResumenPorAutorizar", "Resumen");
    }

    @GetMapping("/obtenerPendientesPorAutorizar")
    public ResponseEntity<Map<String, Object>> obtenerPendientesPorAutorizar(
            @RequestParam(name = "Period", required = false) String period, HttpServletRequest request) {
        return consultarParaAutorizacion(request, period, "BonoTransporteObtenerPorAutorizar", "PorAutorizar");
    }

    @PutMapping("/autorizarperiodo")
    public ResponseEntity<Map<String, Object>> autorizarPeriodo(
            @RequestBody BonosTransporteAutorizarPeriodoRequest datos, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (!(sessionUser instanceof User user) || user.getEmail() == null || user.getEmail().isBlank()) {
            LOGGER.warn("No se pudo autorizar el periodo: no hay usuario de sesion con correo.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }
        if (datos == null || datos.periodo() == null || datos.comentarios() == null) {
            LOGGER.warn("No se pudo autorizar el periodo: datos invalidos.");
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }
        try {
            List<Map<String, Object>> resultado = jdbcTemplate.execute(
                    (ConnectionCallback<List<Map<String, Object>>>) connection -> {
                        List<Map<String, Object>> filas;
                        try (PreparedStatement statement = connection.prepareStatement(
                                "SELECT * FROM public.\"BonoTransporteAutorizarPeriodo\"(?, ?, ?)")) {
                            statement.setString(1, datos.periodo());
                            statement.setString(2, user.getEmail());
                            statement.setString(3, datos.comentarios());
                            try (ResultSet result = statement.executeQuery()) {
                                filas = new RowMapperResultSetExtractor<>(new ColumnMapRowMapper()).extractData(result);
                            }
                        }
                        try (PreparedStatement statement = connection.prepareStatement(
                                "CALL public.\"BonoTransporteProcesarICM\"(?)")) {
                            statement.setString(1, datos.periodo());
                            statement.execute();
                        }
                        sendSftp();
                        try {
                            enviarCorreoAutorizacion(filas, user.getEmail());
                        } catch (RuntimeException ex) {
                            LOGGER.error("El periodo se autorizo, pero no se pudo enviar su notificacion.", ex);
                            try {
                                log.insertLog("BonoTransporteAutorizacion", "AutorizarPeriodo", ex.getMessage());
                            } catch (SQLException | RuntimeException logError) {
                                LOGGER.error("No se pudo registrar el error de notificacion de autorizacion.", logError);
                            }
                        }
                        return filas;
                    });
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("d", resultado));
        } catch (RuntimeException ex) {
            return errorConsulta("AutorizarPeriodo", ex);
        }
    }

    @PutMapping("/rechazarregistro")
    public ResponseEntity<Map<String, Object>> rechazarRegistro(
            @RequestBody BonosTransporteRechazarRegistroRequest datos, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (!(sessionUser instanceof User user) || user.getEmail() == null || user.getEmail().isBlank()) {
            LOGGER.warn("No se pudo rechazar el registro: no hay usuario de sesion con correo.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }
        if (datos == null || datos.detalle() == null || datos.detalle() <= 0 || datos.comentarios() == null) {
            LOGGER.warn("No se pudo rechazar el registro: detalle o comentarios invalidos.");
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }

        List<Map<String, Object>> resultado;
        try {
            resultado = jdbcTemplate.query(
                    "SELECT * FROM public.\"BonoTransporteRechazarRegistro\"(?, ?, ?)",
                    statement -> {
                        statement.setLong(1, datos.detalle());
                        statement.setString(2, user.getEmail());
                        statement.setString(3, datos.comentarios());
                    }, new ColumnMapRowMapper());
        } catch (DataAccessException ex) {
            return errorConsulta("RechazarRegistro", ex);
        }
        try {
            enviarCorreoRechazo(resultado, user.getEmail());
        } catch (RuntimeException ex) {
            LOGGER.error("El rechazo se ejecuto, pero no se pudo enviar su notificacion.", ex);
            try {
                log.insertLog("BonoTransporteAutorizacion", "RechazarRegistro", ex.getMessage());
            } catch (SQLException | RuntimeException logError) {
                LOGGER.error("No se pudo registrar el error de notificacion del rechazo.", logError);
            }
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("d", resultado));
    }

    @PutMapping("/rechazarlote")
    public ResponseEntity<Map<String, Object>> rechazarLote(
            @RequestBody BonosTransporteRechazarLoteRequest datos, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (!(sessionUser instanceof User user) || user.getEmail() == null || user.getEmail().isBlank()) {
            LOGGER.warn("No se pudo rechazar el lote: no hay usuario de sesion con correo.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }
        if (datos == null || datos.loteId() == null || datos.loteId() <= 0
                || datos.periodo() == null || datos.comentarios() == null) {
            LOGGER.warn("No se pudo rechazar el lote: datos invalidos.");
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }
        try {
            List<Map<String, Object>> resultado = jdbcTemplate.query(
                    "SELECT * FROM public.\"BonoTransporteRechazarLote\"(?, ?, ?, ?)",
                    statement -> {
                        statement.setLong(1, datos.loteId());
                        statement.setString(2, datos.periodo());
                        statement.setString(3, user.getEmail());
                        statement.setString(4, datos.comentarios());
                    }, new ColumnMapRowMapper());
            if (resultado.isEmpty()) {
                return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of(
                        "success", false, "message", "No se recibió respuesta de la base de datos"));
            }
            Map<String, Object> row = resultado.get(0);
            Object value = valorCorreo(row, "Resultado");
            if (!(value instanceof Boolean success)) {
                throw new IllegalStateException("Resultado de rechazo de lote invalido.");
            }
            String mensaje = Objects.toString(valorCorreo(row, "Mensaje"), "");
            if (!success) {
                return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                        .body(Map.of("success", false, "message", mensaje));
            }
            try {
                enviarCorreoRechazoLote(resultado, user.getEmail());
            } catch (RuntimeException ex) {
                LOGGER.error("El lote se rechazo, pero no se pudo enviar su notificacion.", ex);
                try {
                    log.insertLog("BonoTransporteAutorizacion", "RechazarLote", ex.getMessage());
                } catch (SQLException | RuntimeException logError) {
                    LOGGER.error("No se pudo registrar el error de notificacion del lote.", logError);
                }
            }
            log.insertLog("Bono de Transporte", "Lote Rechazado", "Se rechazó el lote # " + datos.loteId());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(Map.of("success", true, "message", mensaje, "d", resultado));
        } catch (RuntimeException | SQLException ex) {
            LOGGER.error("No se pudo completar el rechazo del lote; la operacion podria haberse aplicado.", ex);
            try {
                log.insertLog("BonoTransporteAutorizacion", "RechazarLote", ex.toString());
            } catch (SQLException | RuntimeException logError) {
                LOGGER.error("No se pudo registrar el error de rechazo del lote.", logError);
            }
            try {
                log.notificacionError(ex, "BonoTransporteAutorizacion");
            } catch (SQLException | IOException | RuntimeException notificationError) {
                LOGGER.error("No se pudo notificar el error de rechazo del lote.", notificationError);
            }
            return ResponseEntity.internalServerError().cacheControl(CacheControl.noStore()).build();
        }
    }

    @GetMapping("/obtenerDetalle")
    public ResponseEntity<Map<String, Object>> obtenerDetalle(
            @RequestParam(name = "Period", required = false) String period,
            @RequestParam(name = "Lote", required = false) String loteValue,
            HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("User") instanceof User)) {
            LOGGER.warn("No se pudo consultar Detalle: no hay usuario de sesion valido.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }

        long lote;
        try {
            lote = Long.parseLong(loteValue == null ? "" : loteValue.trim());
        } catch (NumberFormatException ex) {
            LOGGER.warn("No se pudo consultar Detalle: lote invalido.");
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
                    .body(Map.of("message", "Selecciona un periodo y lote válidos."));
        }
        if (lote <= 0) {
            LOGGER.warn("No se pudo consultar Detalle: lote invalido.");
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
                    .body(Map.of("message", "Selecciona un periodo y lote válidos."));
        }

        try {
            List<Map<String, Object>> historial = consultarPeriodo("BonoTransporteObtenerHistorial", period);
            boolean existe = historial.stream().anyMatch(row -> loteHistorial(row) == lote);
            if (!existe) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore()).build();
            }
            List<Map<String, Object>> detalle = jdbcTemplate.query(
                    "SELECT * FROM public.\"BonoTransporteObtenerDetalle\"(?)",
                    statement -> statement.setLong(1, lote), new ColumnMapRowMapper());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("d", detalle));
        } catch (DataAccessException | IllegalArgumentException | ArithmeticException ex) {
            return errorConsulta("Detalle", ex);
        }
    }

    private static long loteHistorial(Map<String, Object> row) {
        Object value = row.get("LoteId");
        if (value == null) {
            throw new IllegalArgumentException("El historial no contiene un LoteId valido.");
        }
        return new BigDecimal(value.toString()).longValueExact();
    }

    private ResponseEntity<Map<String, Object>> consultarParaAutorizacion(
            HttpServletRequest request, String period, String functionName, String evento) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("User") instanceof User)) {
            LOGGER.warn("No se pudo consultar {}: no hay usuario de sesion valido.", evento);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }
        try {
            List<Map<String, Object>> resultado = consultarPeriodo(functionName, period);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("d", resultado));
        } catch (DataAccessException ex) {
            return errorConsulta(evento, ex);
        }
    }

    private ResponseEntity<Map<String, Object>> errorConsulta(String evento, Exception ex) {
        LOGGER.error("No se pudo consultar {} de bonos de transporte.", evento, ex);
        try {
            log.insertLog("BonoTransporteAutorizacion", evento, ex.getMessage());
        } catch (SQLException | RuntimeException logError) {
            LOGGER.error("No se pudo registrar el error de consulta de {}.", evento, logError);
        }
        return ResponseEntity.internalServerError().cacheControl(CacheControl.noStore()).build();
    }

    private void sendSftp() throws SQLException {
        EnvioPGPClass envio = envios.getObject();
        envio.setPantalla(EnvioPGPClass.enuPantalla.BonosTransporte);
        envio.enviar();
    }

    private List<Map<String, Object>> consultarPeriodo(String functionName, String period) {
        String query = switch (functionName) {
            case "BonoTransporteObtenerHistorial" ->
                    "SELECT * FROM public.\"BonoTransporteObtenerHistorial\"(?)";
            case "BonoTransporteObtenerResumenPorAutorizar" ->
                    "SELECT * FROM public.\"BonoTransporteObtenerResumenPorAutorizar\"(?)";
            case "BonoTransporteObtenerPorAutorizar" ->
                    "SELECT * FROM public.\"BonoTransporteObtenerPorAutorizar\"(?)";
            case null, default -> throw new IllegalArgumentException("Consulta no disponible.");
        };
        return jdbcTemplate.query(query, statement -> statement.setString(1, period), new ColumnMapRowMapper());
    }

    private void enviarCorreoRechazoLote(List<Map<String, Object>> data, String correoUsuario) {
        if (data == null || data.isEmpty()) {
            LOGGER.debug("No hay datos para enviar el correo de rechazo de lote.");
            return;
        }

        Map<String, Object> row = data.get(0);
        Map<String, String> parametros = parametrosCorreo(row, CAMPOS_CORREO_RECHAZO);
        envioCorreoService.Enviar(19, parametros.get("@UsuarioCarga"), correoUsuario, null, parametros);
    }

    private void enviarCorreoRechazo(List<Map<String, Object>> data, String correoUsuario) {
        if (data == null || data.isEmpty()) {
            LOGGER.debug("No hay datos para enviar el correo de rechazo.");
            return;
        }

        Map<String, Object> row = data.get(0);
        Map<String, String> parametros = parametrosCorreo(row, CAMPOS_CORREO_RECHAZO_REGISTRO);
        Object monto = valorCorreo(row, "Monto");
        Object fecha = valorCorreo(row, "FechaCreacion");
        String usuario = Objects.toString(valorCorreo(row, "Usuario"), "");
        parametros.put("@Monto", formatearMonto(monto, "Monto"));
        parametros.put("@FechaCreacion", FECHA_CORREO.format(fechaCorreo(fecha)));
        envioCorreoService.Enviar(24, usuario, correoUsuario, null, parametros);
    }

    private void enviarCorreoAutorizacion(List<Map<String, Object>> data, String correoUsuario) {
        if (data == null || data.isEmpty()) {
            LOGGER.debug("No hay datos para enviar el correo de autorizacion.");
            return;
        }

        Map<String, Object> row = data.get(0);
        String periodo = Objects.requireNonNull((String) valorCorreo(row, "Periodo"), "Periodo");
        Object totalRegistros = Objects.requireNonNull(valorCorreo(row, "TotalRegistros"), "TotalRegistros");
        long total = new BigDecimal(totalRegistros.toString()).longValueExact();
        Object monto = valorCorreo(row, "MontoTotal");
        String comentarios = Objects.toString(valorCorreo(row, "ComentariosEstatus"), "");
        DecimalFormat formatoEntero = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));
        Map<String, String> parametros = new LinkedHashMap<>();
        parametros.put("@Periodo", periodo);
        parametros.put("@TotalRegistros", formatoEntero.format(total));
        parametros.put("@MontoTotal", formatearMonto(monto, "MontoTotal"));
        parametros.put("@ComentariosEstatus", comentarios);
        envioCorreoService.Enviar(23, correoUsuario, null, null, parametros);
    }

    private static String formatearMonto(Object monto, String campo) {
        DecimalFormat formato = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato.format(new BigDecimal(Objects.requireNonNull(monto, campo).toString()));
    }

    private static Map<String, String> parametrosCorreo(Map<String, Object> row, List<String> campos) {
        Map<String, String> parametros = new LinkedHashMap<>();
        for (String campo : campos) {
            parametros.put("@" + campo, Objects.toString(valorCorreo(row, campo), ""));
        }
        return parametros;
    }

    private static Object valorCorreo(Map<String, Object> row, String campo) {
        if (!row.containsKey(campo)) {
            throw new IllegalArgumentException("Falta el campo de correo: " + campo);
        }
        return row.get(campo);
    }

    private static LocalDateTime fechaCorreo(Object fecha) {
        if (fecha instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        if (fecha instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (fecha instanceof OffsetDateTime dateTime) {
            return dateTime.toLocalDateTime();
        }
        if (fecha instanceof java.sql.Date date) {
            return date.toLocalDate().atStartOfDay();
        }
        if (fecha instanceof LocalDate date) {
            return date.atStartOfDay();
        }
        throw new IllegalArgumentException("FechaCreacion debe ser una fecha valida.");
    }

}
