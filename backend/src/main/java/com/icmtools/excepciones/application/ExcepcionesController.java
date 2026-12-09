package com.icmtools.excepciones.application;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.HtmlUtils;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.excepciones.dto.ConfiguracionExcepcion;
import com.icmtools.excepciones.dto.ExcepcionesConfigRequest;
import com.icmtools.excepciones.dto.ExcepcionesDetalleHistorialRequest;
import com.icmtools.excepciones.dto.ExcepcionesHistorialRequest;
import com.icmtools.excepciones.dto.ExcepcionesInsertDataRequest;
import com.icmtools.excepciones.services.ExcepcionesService;
import com.icmtools.files.application.services.FileService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;


@RestController
@RequestMapping("/excepciones")
public class ExcepcionesController {
    private static final String NOMBRE_PANTALLA = "Excepciones";
    private static final List<String> ENCABEZADOS_RECHAZO = List.of("Empleado", "Fecha", "CCNom", "Monto", "Motivo", "Rechazo");
    private static final Logger LOGGER = LoggerFactory.getLogger(ExcepcionesController.class);
    /** Intentos de carga permitidos. Confirmar: attemptLimit del legado no esta en el repositorio. */
    private static final int LIMITE_INTENTOS = 3;

    /** Modelo con el que el legado enviaba el correo de confirmacion. */
    private static final String MODELO_CORREO = "femcoepdev";
    private static final String MENSAJE_ERROR_CORREO = "Importación completada con exito y guardada en la base de datos, "
            + "pero ha ocurrido un error al enviar el correo de confirmación.";

    private final FileService fileService;
    private final FileClass fileClass;
    private final Path uploadFolder;
    private final ExcepcionesService excepcionesService;
    private final Log log;
    private final ObjectProvider<EnvioPGPClass> enviosPgp;

    public ExcepcionesController(ExcepcionesService excepcionesService,
                                 Log log,
                                 ObjectProvider<EnvioPGPClass> enviosPgp,
                                 FileService fileService, FileClass fileClass,
                                 @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String uploadRoot) {
        this.excepcionesService = excepcionesService;
        this.log = log;
        this.enviosPgp = enviosPgp;
        this.fileService = fileService;
        this.fileClass = fileClass;
        this.uploadFolder = Path.of(uploadRoot).resolve(NOMBRE_PANTALLA);
    }

    @PostMapping(value = "/uploadfile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file, HttpServletRequest request)
            throws IOException {
        User user = usuarioSesion(request);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Session Expired or User Not Authenticated");
        }
        String nombre = file.getOriginalFilename();
        if (file.isEmpty() || nombre == null) {
            return ResponseEntity.ok(Map.of("d", false, "m", "No se recibió ningún archivo."));
        }
        if (file.getSize() > 100L * 1024 * 1024) {
            return ResponseEntity.ok(Map.of("d", false, "m", "El archivo supera el límite de 100 MB."));
        }
        String lower = nombre.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".csv") && !lower.endsWith(".xlsx")) {
            return ResponseEntity.ok(Map.of("d", false, "m", "Tipo de archivo inválido (Solo .xlsx y .csv)."));
        }
        fileClass.saveUploadedFile(file, uploadFolder.toString(), user.getEmail());
        return ResponseEntity.ok(Map.of("d", true));
    }

    private User usuarioSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute("User") instanceof User user
                && user.getEmail() != null && !user.getEmail().isBlank() ? user : null;
    }

    @PostMapping(value = "/insertar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> insertar(@RequestBody ExcepcionesInsertDataRequest request,
                                      HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null) {
            return ResponseEntity.badRequest().body("Session Expired or User Not Authenticated");
        }
        String safeFileType = limpiarTexto(request.FileType());
        String safeExtension = limpiarTexto(request.Extension());
        String safeSociety = limpiarTexto(request.Society());
        String safeDivPer = limpiarTexto(request.PersonnelDivision());
        String safePeriod = limpiarTexto(request.Period());
        String filePath = uploadFolder.resolve(fileClass.getSafeFileName(user.getEmail()) + safeExtension).toString();

        try {
            if (!NOMBRE_PANTALLA.equals(safeFileType)) {
                return ResponseEntity.badRequest().body("Tipo de archivo no válido para Excepciones.");
            }
            Object[][] excelArray = leerArchivo(safeFileType, safeExtension, user.getEmail());
            if (excelArray == null) {
                return ResponseEntity.ok(Map.of("d", false));
            }

            httpRequest.getSession().setAttribute("Periodo", safePeriod);
            httpRequest.getSession().setAttribute("Sociedad", safeSociety);
            httpRequest.getSession().setAttribute("DivisionPersonal", safeDivPer);

            int intentos = excepcionesService.actionTryCount(user.getEmail(), safeDivPer, "GET");
            if (intentos >= LIMITE_INTENTOS) {
                eliminarArchivo(filePath);
                return ResponseEntity.badRequest().body("LIMIT_EXCEED");
            }

            excepcionesService.insertarRegistros(user.getEmail(), getModel(user), safeSociety, safeDivPer,
                    safePeriod, excelArray);
            return ResponseEntity.ok(Map.of("d", true, "f", filePath));
        } catch (IllegalArgumentException ex) {
            eliminarArchivo(filePath);
            incrementarIntentos(user.getEmail(), safeDivPer);
            return ResponseEntity.ok(Map.of("d", false, "r", String.valueOf(ex.getMessage())));
        } catch (Exception ex) {
            System.out.println("Error: " + ex.getMessage());
            ex.printStackTrace();
            eliminarArchivo(filePath);
            incrementarIntentos(user.getEmail(), safeDivPer);
            registrarError(ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    @PostMapping(value = "/validateinfoicm", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> validarInfoIcm(@RequestBody ExcepcionesInsertDataRequest request,
                                            HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null) {
            return ResponseEntity.badRequest().body("Session Expired or User Not Authenticated");
        }
        String safeDivPer = limpiarTexto(request.PersonnelDivision());
        try {
            List<Map<String, Object>> rechazos = excepcionesService.registrosInvalidos(user.getEmail(), getModel(user));
            if (rechazos.isEmpty()) {
                return ResponseEntity.ok(Map.of("d", true));
            }
            List<List<String>> filas = rechazos.stream().map(ExcepcionesController::celdasRechazo).toList();
            return ResponseEntity.ok(Map.of("d", false, "r", tablaRechazos(filas)));
        } catch (Exception ex) {
            incrementarIntentos(user.getEmail(), safeDivPer);
            registrarError(ex);
            try {
                excepcionesService.abortLoad(user.getEmail(), NOMBRE_PANTALLA);
            } catch (Exception abortEx) {
                registrarError(abortEx);
            }
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    @PostMapping(value = "/configuracion/exceptionconfig", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> listarConfiguracion(@RequestBody ExcepcionesConfigRequest request,
                                                 HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null) {
            return ResponseEntity.badRequest().body("Session Expired or User Not Authenticated");
        }
        String sociedad = request.Society();
        String division = request.PersonnelDivision();
        if (sociedad == null || sociedad.isBlank() || "-1".equals(sociedad.trim())
                || division == null || division.isBlank() || "-1".equals(division.trim())) {
            return ResponseEntity.badRequest().body("Por favor seleccione Sociedad y División de Personal.");
        }
        try {
            List<ConfiguracionExcepcion> filas = excepcionesService.listarConfiguracion(
                    user.getEmail(), getModel(user), sociedad.trim(), division.trim());
            if (filas.isEmpty()) {
                return ResponseEntity.ok(Map.of("d", true, "r", ""));
            }
            return ResponseEntity.ok(Map.of("d", true, "r", tablaConfiguracion(filas)));
        } catch (Exception ex) {
            registrarError(ex, "listExceptionsConfiguration");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    @PostMapping(value = "/selectexceptionshistory", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> selectExceptionsHistory(@RequestBody ExcepcionesHistorialRequest request,
                                                     HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null) {
            return ResponseEntity.badRequest().body("Session Expired or User Not Authenticated");
        }
        try {
            List<Map<String, Object>> historial = excepcionesService.historialCargas(
                    user.getEmail(), getModel(user), request.Period(), request.Society(), request.PersonnelDivision());
            if (historial.isEmpty()) {
                return ResponseEntity.ok(Map.of("d", false));
            }
            return ResponseEntity.ok(Map.of("d", tablaHistorial(historial)));
        } catch (Exception ex) {
            registrarError(ex, "SelectExceptionsHistory");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    @PostMapping(value = "/selectexceptionshistorydetails", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> selectExceptionsHistoryDetails(@RequestBody ExcepcionesDetalleHistorialRequest request,
                                                            HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null) {
            return ResponseEntity.badRequest().body("Session Expired or User Not Authenticated");
        }
        try {
            long lote = Long.parseLong(request.LotData().trim());
            List<Map<String, Object>> detalle = excepcionesService.detalleHistorial(
                    user.getEmail(), getModel(user), lote);
            if (detalle.isEmpty()) {
                return ResponseEntity.ok(Map.of("d", false));
            }
            return ResponseEntity.ok(Map.of("d", tablaDetalleHistorial(detalle)));
        } catch (Exception ex) {
            registrarError(ex, "SelectExceptionsHistoryDetails");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    @PostMapping(value = "/insertexceptions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> insertarExcepciones(@RequestBody ExcepcionesInsertDataRequest request,
                                                 HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null) {
            return ResponseEntity.badRequest().body("Session Expired or User Not Authenticated");
        }
        String safeDivPer = limpiarTexto(request.PersonnelDivision());
        try {
            excepcionesService.transferirRegistros(user.getEmail(), getModel(user));
            return ResponseEntity.ok(Map.of("d", true));
        } catch (Exception ex) {
            incrementarIntentos(user.getEmail(), safeDivPer);
            registrarError(ex);
            try {
                excepcionesService.abortLoad(user.getEmail(), NOMBRE_PANTALLA);
            } catch (Exception abortEx) {
                registrarError(abortEx);
            }
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    @PostMapping(value = "/confirmexceptions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> confirmarExcepciones(@RequestBody ExcepcionesInsertDataRequest request,
                                                  HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null) {
            return ResponseEntity.badRequest().body("Session Expired or User Not Authenticated");
        }
        String safeDivPer = limpiarTexto(request.PersonnelDivision());
        try {
            sendSftp();
            long lot = excepcionesService.ultimoLote();
            String cuerpo = excepcionesService.cuerpoCorreo();
            try {
                sendLotMail(user, lot, cuerpo);
            } catch (Exception mailEx) {
                registrarError(mailEx);
                return ResponseEntity.ok(Map.of("d", false, "r", MENSAJE_ERROR_CORREO));
            }
            excepcionesService.actionTryCount(user.getEmail(), safeDivPer, "RESET");
            return ResponseEntity.ok(Map.of("d", true));
        } catch (Exception ex) {
            incrementarIntentos(user.getEmail(), safeDivPer);
            registrarError(ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    private static String tablaConfiguracion(List<ConfiguracionExcepcion> filas) {
        StringBuilder html = new StringBuilder(
                "<table id='Table' class='table table-sm table-hover' style='width:100%;'><thead><tr>"
                        + "<th style='display: none;'>Plaza</th><th style='display: none;'>Distrito</th>"
                        + "<th>CCNom</th><th>Función</th><th>Monto máximo</th>"
                        + "<th>Permite negativo</th><th>Activo</th></tr></thead><tbody>");
        for (ConfiguracionExcepcion fila : filas) {
            html.append("<tr>");
            List<String> celdas = List.of(
                    Objects.toString(fila.plaza(), ""), Objects.toString(fila.district(), ""),
                    Objects.toString(fila.idWageType(), ""), Objects.toString(fila.idJobKey(), ""),
                    "$ " + Objects.toString(fila.maximumValue(), ""));
            for (int i = 0; i < celdas.size(); i++) {
                html.append(i < 2 ? "<td style='display: none;'>" : "<td>")
                        .append(HtmlUtils.htmlEscape(celdas.get(i))).append("</td>");
            }
            celdaBandera(html, fila.allowsNegative());
            celdaBandera(html, fila.isActive());
            html.append("</tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static void celdaBandera(StringBuilder html, boolean valor) {
        html.append("<td><span style='display: none;'>").append(valor)
                .append("</span><i class='fas fa-flag text-").append(valor ? "success" : "danger")
                .append("'></i></td>");
    }

    private static String tablaHistorial(List<Map<String, Object>> filas) {
        StringBuilder html = new StringBuilder(
                "<table id='Table' class='table table-sm table-hover'><thead><tr>"
                        + "<th>Lote</th><th>Fecha</th><th>Usuario</th><th>Periodo</th>"
                        + "<th class='text-center'>Estado</th><th class='text-center'>Opciones</th>"
                        + "</tr></thead><tbody>");
        for (Map<String, Object> fila : filas) {
            String estado = Objects.toString(fila.get("status"), "");
            String fechaEstado = formatoFecha(fila.get("fecha"));
            html.append("<tr>")
                    .append("<td>").append(HtmlUtils.htmlEscape(Objects.toString(fila.get("lot"), ""))).append("</td>")
                    .append("<td>").append(HtmlUtils.htmlEscape(formatoFecha(fila.get("uploaddate")))).append("</td>")
                    .append("<td>").append(HtmlUtils.htmlEscape(Objects.toString(fila.get("usuario"), ""))).append("</td>")
                    .append("<td>").append(HtmlUtils.htmlEscape(Objects.toString(fila.get("period"), ""))).append("</td>")
                    .append("<td class='text-center'>")
                    .append("<span class='text primary' data-toggle='tooltip' data-placement='left' data-html='true' title='")
                    .append(HtmlUtils.htmlEscape(estado)).append("<br><small>")
                    .append(HtmlUtils.htmlEscape(fechaEstado)).append("</small>'>")
                    .append(iconoEstado(estado))
                    .append("</span></td>")
                    .append("<td class='text-center'><span role='button' tabindex='0' class='btn btn-sm btn-outline-primary btn-ver-detalle' title='Ver detalle'><i class='fas fa-eye'></i></span></td>")
                    .append("</tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String tablaDetalleHistorial(List<Map<String, Object>> filas) {
        StringBuilder html = new StringBuilder(
                "<table id='DetailsTable' class='table table-sm table-hover'><thead><tr>"
                        + "<th>Empleado</th><th>Fecha</th><th>CCNom</th><th>Monto</th><th>Motivo</th>"
                        + "</tr></thead><tbody>");
        for (Map<String, Object> fila : filas) {
            html.append("<tr>")
                    .append("<td>").append(HtmlUtils.htmlEscape(Objects.toString(fila.get("payee"), ""))).append("</td>")
                    .append("<td>").append(HtmlUtils.htmlEscape(formatoFecha(fila.get("fecha")))).append("</td>")
                    .append("<td>").append(HtmlUtils.htmlEscape(Objects.toString(fila.get("idwagetype"), ""))).append("</td>")
                    .append("<td>").append(HtmlUtils.htmlEscape(Objects.toString(fila.get("amount"), ""))).append("</td>")
                    .append("<td>").append(HtmlUtils.htmlEscape(Objects.toString(fila.get("reason"), ""))).append("</td>")
                    .append("</tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String iconoEstado(String estado) {
        return switch (estado) {
            case "IMPORTADO" -> "<i class='fas fa-upload fa-fw'></i>";
            case "CARGADO" -> "<i class='fas fa-share-square'></i>";
            case "PROCESADO" -> "<i class='fas fa-lock-open fa-fw'></i>";
            case "ENVIANDO" -> "<i class='fas fa-paper-plane fa-fw'></i>";
            case "ENVIADO A SAP", "CANCELADO" -> "<i class='fas fa-lock fa-fw'></i>";
            case "REEMPLAZADO" -> "<i class='fas fa-exchange-alt fa-fw'></i>";
            default -> "";
        };
    }

    private static List<String> celdasRechazo(Map<String, Object> fila) {
        return List.of(
                Objects.toString(fila.get("payee"), ""),
                formatoFecha(fila.get("fecha")),
                Objects.toString(fila.get("idwagetype"), ""),
                Objects.toString(fila.get("amount"), ""),
                Objects.toString(fila.get("reason"), ""),
                Objects.toString(fila.get("rejectionreason"), ""));
    }

    /**
     * Genera el mensaje de registros rechazados: un texto introductorio seguido de una tabla de nivel superior,
     * para que la pantalla la active como DataTable.
     */
    private static String tablaRechazos(List<List<String>> filas) {
        StringBuilder html = new StringBuilder(
                "<p>Por favor ajuste el archivo de acuerdo a los problemas detectados y vuelva a intentar la carga.</p>"
                        + "<table id='Table' class='table table-sm table-hover'><thead><tr>");
        for (String encabezado : ENCABEZADOS_RECHAZO) {
            html.append("<th>").append(encabezado).append("</th>");
        }
        html.append("</tr></thead><tbody>");
        for (List<String> fila : filas) {
            html.append("<tr>");
            for (String celda : fila) {
                html.append("<td>").append(HtmlUtils.htmlEscape(celda)).append("</td>");
            }
            html.append("</tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    /** Equivalente a Convert.ToDateTime(valor).ToString() del legado (dd/MM/yyyy HH:mm:ss). */
    private static String formatoFecha(Object valor) {
        if (valor == null) {
            return "";
        }
        java.time.LocalDateTime fecha;
        if (valor instanceof java.sql.Timestamp ts) {
            fecha = ts.toLocalDateTime();
        } else if (valor instanceof java.time.LocalDateTime ldt) {
            fecha = ldt;
        } else if (valor instanceof java.time.LocalDate ld) {
            fecha = ld.atStartOfDay();
        } else if (valor instanceof java.util.Date d) {
            fecha = new java.sql.Timestamp(d.getTime()).toLocalDateTime();
        } else {
            return String.valueOf(valor);
        }
        return fecha.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss", java.util.Locale.ROOT));
    }

    private void eliminarArchivo(String filePath) {
        try {
            Files.deleteIfExists(Path.of(filePath));
        } catch (IOException ex) {
            registrarError(ex);
        }
    }

    private void incrementarIntentos(String email, String divisionPersonal) {
        try {
            excepcionesService.actionTryCount(email, divisionPersonal, "INCREMENT");
        } catch (Exception ex) {
            registrarError(ex);
        }
    }

    private static String limpiarTexto(String value) {
        return value == null ? null : value.replaceAll("<[^>]*>", "")
                .replaceAll("[\\p{Cntrl}]", "").replaceAll("[<>\"'`;\\\\]", "").trim();
    }

    /** Filas del archivo cargado; .xlsx se lee aqui para conservar las fechas, .csv usa la lectura compartida. */
    private Object[][] leerArchivo(String fileType, String extension, String email) throws IOException {
        if (".csv".equalsIgnoreCase(extension)) {
            return fileService.getExcelArray(fileType, extension, email, false);
        }
        if (!".xlsx".equalsIgnoreCase(extension)) {
            return null;
        }
        Path archivo = uploadFolder.resolve(fileClass.getSafeFileName(email) + extension);
        return Files.exists(archivo) ? excepcionesService.leerExcel(archivo) : null;
    }

    /** Modelo del usuario; si es DEBUG regresa el modelo por defecto configurado. */
    private String getModel(User user) {
        if ("DEBUG".equalsIgnoreCase(user.getModel())) {
            return "femcoepqa";
        }
        return user.getModel();
    }

    /**
     * Envia el correo de confirmacion del lote (SendMail del legado) con el Excel del lote adjunto.
     * Los errores se propagan: si el correo no sale, la confirmacion falla.
     */
    private void sendLotMail(User user, long lot, String cuerpo) throws Exception {
        List<Map<String, Object>> informacion = excepcionesService.informacionCorreo(lot);
        String archivoXlsx = generarReporte(informacion);
        // excepcionesService.enviarCorreoLote(user.getEmail(), lot, cuerpo, archivoXlsx, MODELO_CORREO);
        excepcionesService.enviarCorreoLote("hzermeno@exsoinf.com", lot, cuerpo, archivoXlsx, MODELO_CORREO);
    }

    private String generarReporte(List<Map<String, Object>> filas) throws IOException {
        List<String> columnas = filas.isEmpty() ? List.of() : List.copyOf(filas.get(0).keySet());
        Object[][] datos = new Object[filas.size() + 1][];
        datos[0] = columnas.toArray();
        for (int i = 0; i < filas.size(); i++) {
            datos[i + 1] = columnas.stream().map(filas.get(i)::get).toArray();
        }
        return fileService.buildXlsx(datos, NOMBRE_PANTALLA);
    }
    /** Registra y notifica el error sin interrumpir la respuesta al cliente. */
    private void registrarError(Exception ex) {
        registrarError(ex, "Insertar");
    }

    private void registrarError(Exception ex, String operacion) {
        try {
            log.insertLog(NOMBRE_PANTALLA, operacion, String.valueOf(ex.getMessage()));
        } catch (Exception logError) {
            LOGGER.error("No se pudo registrar el error en el log de actividad", logError);
        }
        try {
            log.notificacionError(ex, NOMBRE_PANTALLA);
        } catch (Exception notificationError) {
            LOGGER.error("No se pudo enviar la notificación de error", notificationError);
        }
    }

    /** Envia el archivo PGP de la pantalla Excepciones por SFTP mediante EnvioPGPClass. */
    private void sendSftp() throws Exception {
        EnvioPGPClass envio = enviosPgp.getObject();
        envio.setPantalla(EnvioPGPClass.enuPantalla.Excepciones);
        envio.enviar();
    }

}
