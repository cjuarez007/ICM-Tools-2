package com.icmtools.enfoque.application.service;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.icmtools.backend.appcode.Log;
import com.icmtools.shared.plantillacorreo.application.services.EnvioCorreoService;
import com.icmtools.backend.appcode.User;
import org.springframework.beans.factory.annotation.Value;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.enfoque.dto.EnfoqueInsertDataRequest;
import com.icmtools.enfoque.services.EnfoqueService;
import com.icmtools.files.application.services.FileService;
import com.icmtools.files.application.services.FileService.FileTemplate;
import org.springframework.context.annotation.Bean;
import java.time.format.DateTimeParseException;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.shared.services.SharedController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Importacion de Enfoque: replica del EnfoqueController legado (VB.NET).
 */
@RestController
@RequestMapping("/enfoque")
public class EnfoqueController {

    public static final class FechaEnfoque {
        public static final String FORMATOS_ADMITIDOS = "dd/MM/yyyy, dd-MM-yyyy o yyyy-MM-dd";
        private static final DateTimeFormatter FORMATO = new DateTimeFormatterBuilder()
                .appendPattern("dd/MM/").appendValue(ChronoField.YEAR, 4)
                .toFormatter(Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
        private static final DateTimeFormatter DIA_MES_ANIO = DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT)
                .withResolverStyle(ResolverStyle.STRICT);

        private FechaEnfoque() {}

        public static LocalDate parse(String valor) {
            if (valor.length() == 10) {
                if (valor.charAt(4) == '-') {
                    return LocalDate.parse(valor, DateTimeFormatter.ISO_LOCAL_DATE);
                }
                if (valor.charAt(2) == '-') {
                    return LocalDate.parse(valor, DIA_MES_ANIO);
                }
            }
            return LocalDate.parse(valor, FORMATO);
        }

        public static String format(LocalDate fecha) {
            return fecha.format(FORMATO);
        }
    }

    private static final String NOMBRE_PANTALLA = "Enfoque";

    @Bean
    public static FileTemplate plantillaEnfoque() {
        return new FileTemplate(NOMBRE_PANTALLA, FileTemplate.Access.MANAGED) {
            @Override
            public DateTimeFormatter excelDateFormat(int column, short excelFormat) {
                // Excel localiza la fecha corta integrada (14) al abrir el libro.
                return column == 1 && excelFormat == 14 ? FechaEnfoque.FORMATO : null;
            }

            @Override
            public String dateError(String column, String value) {
                if (!"Date".equalsIgnoreCase(column)) {
                    return super.dateError(column, value);
                }
                try {
                    FechaEnfoque.parse(value);
                    return null;
                } catch (DateTimeParseException ex) {
                    return "debe ser una fecha válida en formato " + FechaEnfoque.FORMATOS_ADMITIDOS;
                }
            }
        };
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(EnfoqueController.class);
    /** Plantilla del correo de confirmacion de carga (misma del legado). */
    private static final int PLANTILLA_CONFIRMACION = 12;

    private final String correoAdicional;
    private final String modelo;
    private final FileService fileService;
    private final FileClass fileClass;
    private final Path uploadFolder;
    private final SharedController mensajes;
    private final EnfoqueService enfoqueService;
    private final Log log;
    private final EnvioCorreoService envioCorreoService;
    private final ObjectProvider<EnvioPGPClass> enviosPgp;

    public EnfoqueController(@Value("${icmtools.mail.to:}") String correoAdicional,
                             @Value("${icm.femcoep}") String modelo,
                             EnfoqueService enfoqueService,
                             Log log,
                             EnvioCorreoService envioCorreoService,
                             ObjectProvider<EnvioPGPClass> enviosPgp,
                             FileService fileService, SharedController mensajes, FileClass fileClass,
                             @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String uploadRoot) {
        this.correoAdicional = correoAdicional;
        this.modelo = modelo;
        this.enfoqueService = enfoqueService;
        this.log = log;
        this.envioCorreoService = envioCorreoService;
        this.enviosPgp = enviosPgp;
        this.fileService = fileService;
        this.mensajes = mensajes;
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
        if (nombre == null || nombre.isBlank()) {
            return ResponseEntity.ok(Map.of("d", false, "m", "No se recibió ningún archivo."));
        }
        if (file.getSize() > 100L * 1024 * 1024) {
            return ResponseEntity.ok(Map.of("d", false, "m", "El archivo supera el límite de 100 MB."));
        }
        String lower = nombre.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".csv") && !lower.endsWith(".xlsx")) {
            return ResponseEntity.ok(Map.of("d", false, "m", "Tipo de archivo inválido (Solo .xlsx y .csv)."));
        }
        if (file.isEmpty()) {
            return ResponseEntity.ok(EnfoqueService.resultadoValidacion(EnfoqueService.ERROR_ARCHIVO_VACIO));
        }
        fileClass.saveUploadedFile(file, uploadFolder.toString(), user.getEmail());
        return ResponseEntity.ok(Map.of("d", true));
    }

    private User usuarioSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute("User") instanceof User user
                && user.getEmail() != null && !user.getEmail().isBlank()
                && user.getEmail().equals(fileClass.getSafeFileName(user.getEmail()))
                && !user.getEmail().contains("/") && !user.getEmail().contains("\\") ? user : null;
    }

    @PostMapping("/validate")
    public ResponseEntity<?> validar(@RequestBody CheckFileRequest solicitud, HttpServletRequest request) throws IOException {
        User user = usuarioSesion(request);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Session Expired or User Not Authenticated");
        }
        if (!NOMBRE_PANTALLA.equals(solicitud.fileType()) || !extensionAdmitida(solicitud.extension())) {
            return ResponseEntity.badRequest().body("Módulo o extensión incorrectos.");
        }
        Object[][] filas = EnfoqueService.leerArchivo(fileService, solicitud.extension(), user.getEmail());
        return ResponseEntity.ok(EnfoqueService.validarArchivo(fileService, filas));
    }

    private boolean extensionAdmitida(String extension) {
        return ".csv".equals(extension) || ".xlsx".equals(extension);
    }

    @PostMapping(value = "/insertar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> insertar(@RequestBody EnfoqueInsertDataRequest request,
                                      HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null || user.getModel() == null || user.getModel().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Session Expired or User Not Authenticated");
        }
        try {
            String safeFileType = limpiarTexto(request.FileType());
            String safeExtension = limpiarTexto(request.Extension());
            String personnelDivision = limpiarTexto(request.PersonnelDivision());
            String society = limpiarTexto(request.Society());

            if (personnelDivision == null || personnelDivision.isBlank()) {
                personnelDivision = "-1";
            }
            if (society == null || society.isBlank()) {
                society = "-1";
            }

            if (!NOMBRE_PANTALLA.equals(safeFileType) || !extensionAdmitida(safeExtension)) {
                return ResponseEntity.badRequest().body("Tipo de archivo no válido para Enfoque.");
            }
            Object[][] excelArray = EnfoqueService.leerArchivo(fileService, safeExtension, user.getEmail());
            int countCorrectos = 0;
            int countIncorrectos = 0;
            List<Map<String, Object>> registrosInvalidos = List.of();

            if (excelArray != null) {
                String fileDataJson = enfoqueService.procesarExcelEnfoque(excelArray);
                enfoqueService.importarCatalogosEnfoque(modelo);
                countCorrectos = enfoqueService.ejecutarValidaciones(
                        user.getEmail(), modelo, LocalDateTime.now(),
                        society, personnelDivision, fileDataJson);
                registrosInvalidos = enfoqueService.registrosInvalidos();
                countIncorrectos = registrosInvalidos.size();
            }

            String filePath = countIncorrectos > 0
                    ? generarReporte(registrosInvalidos)
                    : "";

            int codigoRespuesta;
            String mensaje;
            int cantidadTotal = countCorrectos + countIncorrectos;

            if (cantidadTotal == 0) {
                codigoRespuesta = 0;
                mensaje = mensajes.getMessage(NOMBRE_PANTALLA, "ArchivoSinDatosValidos");
                log.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "No se encontraron registros por importar");
            } else if (countIncorrectos == cantidadTotal) {
                codigoRespuesta = 0;
                mensaje = mensajes.getMessage(NOMBRE_PANTALLA, "ArchivoSinDatosValidos");
                log.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "No se encontraron registros válidos por importar. Inválidos: " + cantidadTotal);
            } else if (countIncorrectos > 0) {
                codigoRespuesta = 2;
                mensaje = mensajes.getMessage(NOMBRE_PANTALLA, "CargaParcial", cantidadTotal, countIncorrectos);
                sendSuccessResponse(user);
                sendSftp();
                log.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "Se realizó una carga parcial. Enviados: " + cantidadTotal
                                + ". Insertados: " + countCorrectos
                                + ". Inválidos: " + countIncorrectos);
            } else {
                codigoRespuesta = 1;
                mensaje = mensajes.getMessage(NOMBRE_PANTALLA, "CargaCompleta");
                sendSuccessResponse(user);
                sendSftp();
                log.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "Se realizó una carga exitosa. Insertados: " + cantidadTotal);
            }

            return ResponseEntity.ok(Map.of("d", codigoRespuesta, "f", filePath, "r", mensaje,
                    "registros", Map.of("enviados", cantidadTotal, "insertados", countCorrectos,
                            "invalidos", countIncorrectos)));

        } catch (Exception ex) {
            registrarError(ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    private static String limpiarTexto(String value) {
        return value == null ? null : value.replaceAll("<[^>]*>", "")
                .replaceAll("[\\p{Cntrl}]", "").replaceAll("[<>\"'`;\\\\]", "").trim();
    }

    /**
     * Envia el correo de confirmacion (PlantillaCorreo 12) con el Excel de
     * Enfoque_InformacionCorreo adjunto. Si el envio falla, la carga continua
     * y el incidente queda registrado.
     */
    private void sendSuccessResponse(User user) {
        try {
            List<Map<String, Object>> informacion = enfoqueService.informacionCorreo();
            String archivoXlsx = generarReporte(informacion);
            envioCorreoService.Enviar(PLANTILLA_CONFIRMACION, destinatariosConfirmacion(user),
                    null, archivoXlsx, null, modelo);
        } catch (Exception ex) {
            registrarFalloCorreo(ex);
        }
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

    /** Destinatarios del correo de confirmacion: usuario de la carga mas el adicional configurado. */
    private String destinatariosConfirmacion(User user) {
        String destinatarios = user.getEmail();
        String adicional = correoAdicional;
        if (adicional == null || adicional.isBlank()) {
            return destinatarios;
        }
        if (destinatarios == null || destinatarios.isBlank()) {
            return adicional;
        }
        return destinatarios + ";" + adicional;
    }

    /** Registra en el log de la aplicacion que no se pudo enviar el correo de confirmacion. */
    private void registrarFalloCorreo(Exception ex) {
        try {
            log.insertApplicationLog(NOMBRE_PANTALLA, "EnvioCorreo", "Error",
                    "No se pudo enviar el correo de confirmación: " + ex.getMessage());
        } catch (Exception logError) {
            LOGGER.error("No se pudo registrar el fallo del correo de confirmación", logError);
        }
        LOGGER.warn("Correo de confirmación de Enfoque no enviado: {}", ex.getMessage());
    }

    /** Registra y notifica el error sin interrumpir la respuesta al cliente. */
    private void registrarError(Exception ex) {
        try {
            log.insertLog(NOMBRE_PANTALLA, "Insertar", String.valueOf(ex.getMessage()));
        } catch (Exception logError) {
            LOGGER.error("No se pudo registrar el error en el log de actividad", logError);
        }
        try {
            log.notificacionError(ex, NOMBRE_PANTALLA);
        } catch (Exception notificationError) {
            LOGGER.error("No se pudo enviar la notificación de error", notificationError);
        }
    }

    /**
     * Envia el archivo PGP de la pantalla Enfoque por SFTP mediante
     * EnvioPGPClass (instancia nueva por operacion, alcance prototype).
     */
    private void sendSftp() throws Exception {
        EnvioPGPClass envio = enviosPgp.getObject();
        envio.setPantalla(EnvioPGPClass.enuPantalla.Enfoque);
        envio.enviar();
    }
}
