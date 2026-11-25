package com.icmtools.backend.controllers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.icmtools.backend.config.IcmToolsProperties;
import com.icmtools.backend.models.UserSession;
import com.icmtools.backend.security.CsrfTokenValidator;
import com.icmtools.backend.services.CatalogImportService;
import com.icmtools.backend.services.EnfoqueService;
import com.icmtools.backend.services.FileStorageService;
import com.icmtools.backend.services.LogService;
import com.icmtools.backend.services.MailService;
import com.icmtools.backend.services.MessageService;
import com.icmtools.backend.services.SanitizationService;
import com.icmtools.backend.services.SftpService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Importacion de Enfoque: replica del EnfoqueController legado (VB.NET).
 */
@RestController
@RequestMapping("/api/enfoque")
public class EnfoqueController {

    private static final String NOMBRE_PANTALLA = "Enfoque";

    private final IcmToolsProperties props;
    private final CsrfTokenValidator csrfValidator;
    private final SanitizationService sanitization;
    private final FileStorageService fileStorage;
    private final CatalogImportService catalogImport;
    private final EnfoqueService enfoqueService;
    private final MessageService messageService;
    private final LogService logService;
    private final MailService mailService;
    private final SftpService sftpService;

    public EnfoqueController(IcmToolsProperties props,
                             CsrfTokenValidator csrfValidator,
                             SanitizationService sanitization,
                             FileStorageService fileStorage,
                             CatalogImportService catalogImport,
                             EnfoqueService enfoqueService,
                             MessageService messageService,
                             LogService logService,
                             MailService mailService,
                             SftpService sftpService) {
        this.props = props;
        this.csrfValidator = csrfValidator;
        this.sanitization = sanitization;
        this.fileStorage = fileStorage;
        this.catalogImport = catalogImport;
        this.enfoqueService = enfoqueService;
        this.messageService = messageService;
        this.logService = logService;
        this.mailService = mailService;
        this.sftpService = sftpService;
    }

    public record ConfirmExceptionsRequest(
            String FileType,
            String Extension,
            String Society,
            String PersonnelDivision
    ) {}

    @PostMapping("/insertar")
    public ResponseEntity<?> insertar(@RequestBody ConfirmExceptionsRequest request,
                                      HttpServletRequest httpRequest,
                                      HttpSession session) {
        UserSession user = currentUser(session);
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

            Object[][] excelArray = fileStorage.getExcelArray(safeFileType, safeExtension);
            int countCorrectos = 0;
            int countIncorrectos = 0;
            List<Map<String, Object>> registrosInvalidos = List.of();

            catalogImport.importarCatalogosEnfoque(getModel(user));

            if (excelArray != null) {
                String fileDataJson = enfoqueService.procesarExcelEnfoque(excelArray);
                countCorrectos = enfoqueService.ejecutarValidaciones(
                        user.getEmail(), getModel(user), LocalDateTime.now(),
                        society, personnelDivision, fileDataJson);
                registrosInvalidos = enfoqueService.registrosInvalidos();
                countIncorrectos = registrosInvalidos.size();
            }

            String filePath = countIncorrectos > 0
                    ? fileStorage.buildXlsx(registrosInvalidos, NOMBRE_PANTALLA)
                    : "";

            int codigoRespuesta;
            String mensaje;
            int cantidadTotal = countCorrectos + countIncorrectos;

            if (cantidadTotal == 0) {
                codigoRespuesta = 0;
                mensaje = messageService.getMessage(NOMBRE_PANTALLA, "SinImportacion");
                logService.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "No se encontraron registros por importar", user.getEmail());
            } else if (countIncorrectos == cantidadTotal) {
                codigoRespuesta = 0;
                mensaje = messageService.getMessage(NOMBRE_PANTALLA, "SinImportacion", cantidadTotal, countIncorrectos);
                logService.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "No se encontraron registros válidos por importar. Inválidos: " + cantidadTotal, user.getEmail());
            } else if (countIncorrectos > 0) {
                codigoRespuesta = 2;
                mensaje = messageService.getMessage(NOMBRE_PANTALLA, "CargaParcial", cantidadTotal, countIncorrectos);
                sendSuccessResponse(user);
                sendSftp(safeFileType, safeExtension);
                logService.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "Se realizó una carga parcial. Enviados: " + cantidadTotal
                                + ". Insertados: " + countCorrectos
                                + ". Inválidos: " + countIncorrectos, user.getEmail());
            } else {
                codigoRespuesta = 1;
                mensaje = messageService.getMessage(NOMBRE_PANTALLA, "CargaCompleta", cantidadTotal);
                sendSuccessResponse(user);
                sendSftp(safeFileType, safeExtension);
                logService.insertLog(NOMBRE_PANTALLA, "Insertar",
                        "Se realizó una carga exitosa. Insertados: " + cantidadTotal, user.getEmail());
            }

            return ResponseEntity.ok(Map.of("d", codigoRespuesta, "f", filePath, "r", mensaje));

        } catch (Exception ex) {
            logService.insertLog(NOMBRE_PANTALLA, "Insertar", String.valueOf(ex.getMessage()), user.getEmail());
            logService.notificacionError(ex, NOMBRE_PANTALLA);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    /** Usuario de la sesion HTTP; mientras no exista login, permite el usuario de desarrollo configurado. */
    private UserSession currentUser(HttpSession session) {
        Object attribute = session.getAttribute("User");
        if (attribute instanceof UserSession user) {
            return user;
        }
        String devEmail = props.getDevUser().getEmail();
        if (devEmail != null && !devEmail.isBlank()) {
            return new UserSession(devEmail, props.getDevUser().getModel());
        }
        return null;
    }

    /** Modelo del usuario; si es DEBUG regresa el modelo por defecto configurado. */
    private String getModel(UserSession user) {
        if ("DEBUG".equals(user.getModel())) {
            return props.getDebugModel();
        }
        return user.getModel();
    }

    /** Envia el correo de confirmacion con el Excel de Enfoque_InformacionCorreo adjunto. */
    private void sendSuccessResponse(UserSession user) throws Exception {
        List<Map<String, Object>> informacion = enfoqueService.informacionCorreo();
        String archivoXlsx = fileStorage.buildXlsx(informacion, NOMBRE_PANTALLA);
        mailService.enviar(user.getEmail(), archivoXlsx);
    }

    /** Envia el archivo cargado por SFTP (EnvioPGPClass del legado). */
    private void sendSftp(String fileType, String extension) {
        String ext = extension == null || extension.isBlank() ? ".xlsx"
                : (extension.startsWith(".") ? extension : "." + extension);
        sftpService.enviar(fileStorage.uploadDir().resolve(fileType + ext.toLowerCase()));
    }
}
