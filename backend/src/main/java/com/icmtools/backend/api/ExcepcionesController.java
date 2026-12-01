package com.icmtools.backend.api;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.icmtools.backend.api.FileControllerFunctions;
import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.PlantillaCorreo;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.config.IcmToolsProperties;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.security.CsrfTokenValidator;
import com.icmtools.backend.services.CatalogImportService;
import com.icmtools.backend.services.EnfoqueService;
import com.icmtools.backend.services.ExcepcionesService;
import com.icmtools.backend.services.ExceptionsService;
import com.icmtools.backend.services.MessageService;
import com.icmtools.backend.services.SanitizationService;
import com.icmtools.backend.services.SftpService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/excepciones")
public class ExcepcionesController {
    private static final String NOMBRE_PANTALLA = "Excepciones";
    private static final Logger LOGGER = LoggerFactory.getLogger(ExcepcionesController.class);
    /** Plantilla del correo de confirmacion de carga (misma del legado). */
    private static final int PLANTILLA_CONFIRMACION = 12; //Ajustar

    private final IcmToolsProperties props;
    private final CsrfTokenValidator csrfValidator;
    private final SanitizationService sanitization;
    private final FileControllerFunctions fileFunctions;
    private final ExceptionsService enfoqueService;
    private final MessageService messageService;
    private final Log log;
    private final ObjectProvider<PlantillaCorreo> plantillas;
    private final ObjectProvider<EnvioPGPClass> enviosPgp;

    public ExcepcionesController(IcmToolsProperties props,
                             CsrfTokenValidator csrfValidator,
                             SanitizationService sanitization,
                             ExceptionsService enfoqueService,
                             MessageService messageService,
                             Log log,
                             ObjectProvider<PlantillaCorreo> plantillas,
                             ObjectProvider<EnvioPGPClass> enviosPgp,
                             @Value("${app.uploaded-files-dir:./UploadedFiles}") String uploadedFilesDirectory) {
        this.csrfValidator = csrfValidator;
        this.props = props;
        this.sanitization = sanitization;
        this.enfoqueService = enfoqueService;
        this.messageService = messageService;
        this.log = log;
        this.plantillas = plantillas;
        this.enviosPgp = enviosPgp;
        this.fileFunctions = new FileControllerFunctions(Path.of(uploadedFilesDirectory));
    }

    public record ConfirmExceptionsRequest(
            String FileType,
            String Extension,
            String Society,
            String PersonnelDivision
    ) {}

    @GetMapping("/csrf")
    public ResponseEntity<Map<String, String>> csrf(HttpServletRequest request, HttpServletResponse response,
                                                     HttpSession session) {
        String token = csrfValidator.tokenForSession(session);
        ResponseCookie cookie = ResponseCookie.from(CsrfTokenValidator.COOKIE_NAME, token)
                .httpOnly(true).secure(request.isSecure()).sameSite("Lax").path("/").build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(Map.of("token", token));
    }

    @PostMapping("/insertar")
    public ResponseEntity<?> insertar(@RequestBody ConfirmExceptionsRequest request,
                                      HttpServletRequest httpRequest,
                                      HttpSession session) {
        User user = currentUser(session);
        if (user == null) {
            return ResponseEntity.badRequest().body("Session Expired or User Not Authenticated");
        }
        try {
            if (!csrfValidator.isValid(httpRequest)) {
                return ResponseEntity.badRequest().body("Token de Seguridad Inválido");
            }

            String safeFileType = sanitization.texto(request.FileType());
            String safeExtension = sanitization.texto(request.Extension());
            String personnelDivision = sanitization.texto(request.PersonnelDivision());
            String society = sanitization.texto(request.Society());

            if (personnelDivision == null || personnelDivision.isBlank()) {
                personnelDivision = "-1";
            }
            if (society == null || society.isBlank()) {
                society = "-1";
            }

            Object[][] excelArray = fileFunctions.getExcelArray(safeFileType, safeExtension);
            int countCorrectos = 0;
            int countIncorrectos = 0;
            List<Map<String, Object>> registrosInvalidos = List.of();

            enfoqueService.importarCatalogosEnfoque(getModel(user));

            if (excelArray != null) {
                String fileDataJson = enfoqueService.procesarExcelEnfoque(excelArray);
                countCorrectos = enfoqueService.ejecutarValidaciones(
                        user.getEmail(), getModel(user), LocalDateTime.now(),
                        society, personnelDivision, fileDataJson);
                registrosInvalidos = enfoqueService.registrosInvalidos();
                countIncorrectos = registrosInvalidos.size();
            }

            String filePath = countIncorrectos > 0
                    ? fileFunctions.buildXlsx(registrosInvalidos, NOMBRE_PANTALLA)
                    : "";

            int codigoRespuesta;
            String mensaje;
            int cantidadTotal = countCorrectos + countIncorrectos;

            if (cantidadTotal == 0) {
                codigoRespuesta = 0;
                mensaje = messageService.getMessage(NOMBRE_PANTALLA, "SinImportacion");
                log.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "No se encontraron registros por importar");
            } else if (countIncorrectos == cantidadTotal) {
                codigoRespuesta = 0;
                mensaje = messageService.getMessage(NOMBRE_PANTALLA, "SinImportacion", cantidadTotal, countIncorrectos);
                log.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "No se encontraron registros válidos por importar. Inválidos: " + cantidadTotal);
            } else if (countIncorrectos > 0) {
                codigoRespuesta = 2;
                mensaje = messageService.getMessage(NOMBRE_PANTALLA, "CargaParcial", cantidadTotal, countIncorrectos);
                sendSuccessResponse(user);
                sendSftp();
                log.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "Se realizó una carga parcial. Enviados: " + cantidadTotal
                                + ". Insertados: " + countCorrectos
                                + ". Inválidos: " + countIncorrectos);
            } else {
                codigoRespuesta = 1;
                mensaje = messageService.getMessage(NOMBRE_PANTALLA, "CargaCompleta", cantidadTotal);
                sendSuccessResponse(user);
                sendSftp();
                log.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "Se realizó una carga exitosa. Insertados: " + cantidadTotal);
            }

            return ResponseEntity.ok(Map.of("d", codigoRespuesta, "f", filePath, "r", mensaje));

        } catch (Exception ex) {
            registrarError(ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    /** Modelo del usuario; si es DEBUG regresa el modelo por defecto configurado. */
    private String getModel(User user) {
        if ("DEBUG".equals(user.getModel())) {
            return props.getDebugModel();
        }
        return user.getModel();
    }

    /** Usuario de la sesion HTTP; mientras no exista login, permite el usuario de desarrollo configurado. */
    private User currentUser(HttpSession session) {
        Object attribute = session.getAttribute("User");
        if (attribute instanceof User user) {
            return user;
        }
        String devEmail = props.getDevUser().getEmail();
        if (devEmail != null && !devEmail.isBlank()) {
            User devUser = new User();
            devUser.setEmail(devEmail);
            devUser.setModel(props.getDevUser().getModel());
            devUser.setAuthenticated(true);
            // Se guarda en sesion para que Log registre la actividad con este usuario.
            session.setAttribute("User", devUser);
            return devUser;
        }
        return null;
    }

    /**
     * Envia el correo de confirmacion (PlantillaCorreo 12) con el Excel de
     * Enfoque_InformacionCorreo adjunto. Si el envio falla, la carga continua
     * y el incidente queda registrado.
     */
    private void sendSuccessResponse(User user) {
        try {
            List<Map<String, Object>> informacion = enfoqueService.informacionCorreo();
            String archivoXlsx = fileFunctions.buildXlsx(informacion, NOMBRE_PANTALLA);
            PlantillaCorreo correo = plantillas.getObject();
            correo.setDestinatarios(destinatariosConfirmacion(user));
            correo.setArchivoAdjunto(archivoXlsx);
            correo.enviar(PLANTILLA_CONFIRMACION);
        } catch (Exception ex) {
            registrarFalloCorreo(ex);
        }
    }

    /** Destinatarios del correo de confirmacion: usuario de la carga mas el adicional configurado. */
    private String destinatariosConfirmacion(User user) {
        String destinatarios = user.getEmail();
        String adicional = props.getMail().getTo();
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
