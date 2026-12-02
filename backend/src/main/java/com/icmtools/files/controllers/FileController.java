package com.icmtools.files.controllers;

import com.icmtools.backend.appcode.User;
import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.dto.DeleteFileRequest;
import com.icmtools.files.application.dto.ValidateFileRequest;
import com.icmtools.files.application.services.FileService;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/files")
public class FileController {

    private static final Logger LOGGER = LoggerFactory.getLogger(FileController.class);
    private final FileService fileService;
    private final Log log;
    private final FileClass files;
    private final String uploadRoot;

    public FileController(FileService fileService, Log log, FileClass files,
            @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String uploadRoot) {
        this.fileService = fileService;
        this.log = log;
        this.files = files;
        this.uploadRoot = uploadRoot;
    }

    @PostMapping("/validate")
    public Map<String, Object> validate(@RequestBody ValidateFileRequest request, HttpServletRequest httpRequest) throws IOException {
        try {
            return filesFor(request.fileType(), httpRequest).validate(request);
        } catch (IOException | RuntimeException error) {
            registrarErrorValidacion(error);
            throw error;
        }
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Void> unreadableRequest(HttpMessageNotReadableException error,
            HttpServletRequest request) {
        if (request.getRequestURI().endsWith("/files/validate")) {
            registrarErrorValidacion(error);
        }
        LOGGER.warn("No se pudo leer la solicitud HTTP", error);
        return ResponseEntity.badRequest().build();
    }

    private void registrarErrorValidacion(Exception error) {
        try {
            log.insertLog("FileController", "Validate",
                    error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
        } catch (SQLException | RuntimeException logError) {
            if (logError != error) {
                error.addSuppressed(logError);
            }
            LOGGER.error("No se pudo registrar el error de validacion", logError);
        }
    }

    @PostMapping("/checkexists")
    public Map<String, Object> checkExists(@RequestBody CheckFileRequest request, HttpServletRequest httpRequest) throws IOException {
        return filesFor(request.fileType(), httpRequest).checkExists(request);
    }

    private FileService filesFor(String module, HttpServletRequest request) {
        if (!SessionUploadFiles.appliesTo(module)) {
            return fileService;
        }
        String email = sessionEmail(request);
        if (!email.equals(files.getSafeFileName(email)) || email.contains("/") || email.contains("\\")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo de sesion no valido");
        }
        return new SessionUploadFiles(files, uploadRoot, module, email);
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> download(@RequestParam String filename) throws IOException {
        Path file = fileService.findDownload(filename);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }

        ByteArrayResource resource = new ByteArrayResource(Files.readAllBytes(file));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.getFileName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    @DeleteMapping("/delete")
    public Map<String, Object> delete(@RequestBody DeleteFileRequest request) throws IOException {
        return fileService.delete(request);
    }

    /**
     * Elimina el archivo cargado por el usuario de la sesion en el modulo indicado.
     * @param request modulo y extension del archivo cargado
     * @param httpRequest solicitud que contiene la sesion
     * @return resultado de la eliminacion
     * @throws IOException si no se puede eliminar el archivo
     */
    @DeleteMapping("/deleteuploaded")
    public Map<String, Object> deleteUploaded(@RequestBody CheckFileRequest request,
            HttpServletRequest httpRequest) throws IOException {
        return fileService.deleteUploaded(request, sessionEmail(httpRequest));
    }

    private String sessionEmail(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (!(sessionUser instanceof User user) || user.getEmail() == null || user.getEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere un usuario de sesion con correo");
        }
        return user.getEmail();
    }

    @DeleteMapping("/deleteall")
    public Map<String, Object> deleteAll(@RequestBody DeleteFileRequest request) throws IOException {
        return fileService.deleteAll(request);
    }
}
