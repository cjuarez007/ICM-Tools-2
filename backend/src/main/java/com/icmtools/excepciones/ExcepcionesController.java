package com.icmtools.excepciones;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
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

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.backend.customservice.PostgreService;
import com.icmtools.excepciones.dto.ExcepcionesInsertDataRequest;
import com.icmtools.excepciones.services.ExcepcionesService;
import com.icmtools.files.application.services.FileService;
import com.icmtools.shared.services.SharedController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;


@RestController
@RequestMapping("/excepciones")
public class ExcepcionesController {
    private static final String NOMBRE_PANTALLA = "Excepciones";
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
    private final SharedController mensajes;
    private final ExcepcionesService excepcionesService;
    private final PostgreService postgreService;
    private final Log log;
    private final ObjectProvider<EnvioPGPClass> enviosPgp;

    public ExcepcionesController(ExcepcionesService excepcionesService,
                                 Log log,
                                 ObjectProvider<EnvioPGPClass> enviosPgp,
                                 FileService fileService, SharedController mensajes, FileClass fileClass,
                                 PostgreService postgreService,
                                 @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String uploadRoot) {
        this.excepcionesService = excepcionesService;
        this.postgreService = postgreService;
        this.log = log;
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

    // @PostMapping(value = "/insertar", consumes = MediaType.APPLICATION_JSON_VALUE)
    // public ResponseEntity<?> insertar(@RequestBody ExcepcionesInsertDataRequest request,
    //                                   HttpServletRequest httpRequest) {
    //     User user = usuarioSesion(httpRequest);
    //     if (user == null || user.getModel() == null || user.getModel().isBlank()) {
    //         return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Session Expired or User Not Authenticated");
    //     }
    //     try {
    //         String safeFileType = limpiarTexto(request.FileType());
    //         String safeExtension = limpiarTexto(request.Extension());
    //         String personnelDivision = limpiarTexto(request.PersonnelDivision());
    //         String society = limpiarTexto(request.Society());

    //         if (personnelDivision == null || personnelDivision.isBlank()) {
    //             personnelDivision = "-1";
    //         }
    //         if (society == null || society.isBlank()) {
    //             society = "-1";
    //         }

    //         if (!NOMBRE_PANTALLA.equals(safeFileType)) {
    //             return ResponseEntity.badRequest().body("Tipo de archivo no válido para Excepciones.");
    //         }
    //         Object[][] excelArray = fileService.getExcelArray(safeFileType, safeExtension, user.getEmail(), false);
    //         int countCorrectos = 0;
    //         int countIncorrectos = 0;
    //         List<Map<String, Object>> registrosInvalidos = List.of();

    //         if (excelArray != null) {
    //             String fileDataJson = excepcionesService.procesarExcelExcepciones(excelArray);
    //             countCorrectos = excepcionesService.ejecutarValidaciones(
    //                     user.getEmail(), getModel(user), LocalDateTime.now(),
    //                     society, personnelDivision, fileDataJson);
    //             registrosInvalidos = excepcionesService.registrosInvalidos();
    //             countIncorrectos = registrosInvalidos.size();
    //         }

    //         String filePath = countIncorrectos > 0
    //                 ? generarReporte(registrosInvalidos)
    //                 : "";

    //         int codigoRespuesta;
    //         String mensaje;
    //         int cantidadTotal = countCorrectos + countIncorrectos;

    //         if (cantidadTotal == 0) {
    //             codigoRespuesta = 0;
    //             mensaje = mensajes.getMessage(NOMBRE_PANTALLA, "SinImportacion");
    //             log.insertLog(NOMBRE_PANTALLA, "Insertar",
    //                     "No se encontraron registros por importar");
    //         } else if (countIncorrectos == cantidadTotal) {
    //             codigoRespuesta = 0;
    //             mensaje = mensajes.getMessage(NOMBRE_PANTALLA, "SinImportacion", cantidadTotal, countIncorrectos);
    //             log.insertLog(NOMBRE_PANTALLA, "Insertar",
    //                     "No se encontraron registros válidos por importar. Inválidos: " + cantidadTotal);
    //         } else if (countIncorrectos > 0) {
    //             codigoRespuesta = 2;
    //             mensaje = mensajes.getMessage(NOMBRE_PANTALLA, "CargaParcial", cantidadTotal, countIncorrectos);
    //             sendSuccessResponse(user);
    //             sendSftp();
    //             log.insertLog(NOMBRE_PANTALLA, "Insertar",
    //                     "Se realizó una carga parcial. Enviados: " + cantidadTotal
    //                             + ". Insertados: " + countCorrectos
    //                             + ". Inválidos: " + countIncorrectos);
    //         } else {
    //             codigoRespuesta = 1;
    //             mensaje = mensajes.getMessage(NOMBRE_PANTALLA, "CargaCompleta", cantidadTotal);
    //             sendSuccessResponse(user);
    //             sendSftp();
    //             log.insertLog(NOMBRE_PANTALLA, "Insertar",
    //                     "Se realizó una carga exitosa. Insertados: " + cantidadTotal);
    //         }

    //         return ResponseEntity.ok(Map.of("d", codigoRespuesta, "f", filePath, "r", mensaje,
    //                 "registros", Map.of("enviados", cantidadTotal, "insertados", countCorrectos,
    //                         "invalidos", countIncorrectos)));

    //     } catch (Exception ex) {
    //         registrarError(ex);
    //         return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
    //                 .body(Map.of("error", String.valueOf(ex.getMessage())));
    //     }
    // }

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
            Object[][] excelArray = fileService.getExcelArray(safeFileType, safeExtension, user.getEmail(), false);
            if (excelArray == null) {
                return ResponseEntity.ok(Map.of("d", false));
            }

            httpRequest.getSession().setAttribute("Periodo", safePeriod);
            httpRequest.getSession().setAttribute("Sociedad", safeSociety);
            httpRequest.getSession().setAttribute("DivisionPersonal", safeDivPer);

            int intentos = postgreService.actionTryCount(user.getEmail(), safeDivPer, "GET");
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
            List<String> filas = rechazos.stream().map(ExcepcionesController::filaRechazo).toList();
            String tabla = mensajes.getMessage(NOMBRE_PANTALLA, "registrosinvalidos",
                    List.of("Empleado", "Fecha", "CCNom", "Monto", "Motivo", "Rechazo"), filas);
            return ResponseEntity.ok(Map.of("d", false, "r", tabla));
        } catch (Exception ex) {
            incrementarIntentos(user.getEmail(), safeDivPer);
            registrarError(ex);
            try {
                postgreService.abortLoad(user.getEmail(), NOMBRE_PANTALLA);
            } catch (Exception abortEx) {
                registrarError(abortEx);
            }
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
                postgreService.abortLoad(user.getEmail(), NOMBRE_PANTALLA);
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
            postgreService.actionTryCount(user.getEmail(), safeDivPer, "RESET");
            return ResponseEntity.ok(Map.of("d", true));
        } catch (Exception ex) {
            incrementarIntentos(user.getEmail(), safeDivPer);
            registrarError(ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    private static String filaRechazo(Map<String, Object> fila) {
        return String.join("|",
                Objects.toString(fila.get("payee"), ""),
                formatoFecha(fila.get("fecha")),
                Objects.toString(fila.get("idwagetype"), ""),
                Objects.toString(fila.get("amount"), ""),
                Objects.toString(fila.get("reason"), ""),
                Objects.toString(fila.get("rejectionreason"), ""));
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
            postgreService.actionTryCount(email, divisionPersonal, "INCREMENT");
        } catch (Exception ex) {
            registrarError(ex);
        }
    }

    private static String limpiarTexto(String value) {
        return value == null ? null : value.replaceAll("<[^>]*>", "")
                .replaceAll("[\\p{Cntrl}]", "").replaceAll("[<>\"'`;\\\\]", "").trim();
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
        excepcionesService.enviarCorreoLote(user.getEmail(), lot, cuerpo, archivoXlsx, MODELO_CORREO);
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

    /** Envia el archivo PGP de la pantalla Excepciones por SFTP mediante EnvioPGPClass. */
    private void sendSftp() throws Exception {
        EnvioPGPClass envio = enviosPgp.getObject();
        envio.setPantalla(EnvioPGPClass.enuPantalla.Excepciones);
        envio.enviar();
    }

}
