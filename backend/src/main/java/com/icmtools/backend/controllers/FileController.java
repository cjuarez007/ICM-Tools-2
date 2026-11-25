package com.icmtools.backend.controllers;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.icmtools.backend.services.FileStorageService;
import com.icmtools.backend.services.LogService;

/**
 * Manejo de archivos: subida del Excel desde la pagina, descarga y borrado
 * del archivo de errores generado por las importaciones.
 */
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileStorageService fileStorage;
    private final LogService logService;

    public FileController(FileStorageService fileStorage, LogService logService) {
        this.fileStorage = fileStorage;
        this.logService = logService;
    }

    public record DeleteFileRequest(String FilePath) {
    }

    @PostMapping("/upload")
    public ResponseEntity<Map<String, Object>> upload(@RequestPart("file") MultipartFile file,
                                                      @RequestParam("fileType") String fileType) {
        try {
            Path stored = fileStorage.store(file, fileType);
            return ResponseEntity.ok(Map.of("d", true, "m", stored.getFileName().toString()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("d", false, "m", ex.getMessage()));
        } catch (Exception ex) {
            logService.insertLog("Files", "Upload", String.valueOf(ex.getMessage()));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("d", false, "m", "No se pudo guardar el archivo."));
        }
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> download(@RequestParam("filename") String filename) {
        Path file = fileStorage.resolveOutputFile(filename);
        if (!Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.getFileName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(file));
    }

    @DeleteMapping("/delete")
    public ResponseEntity<Void> delete(@RequestBody DeleteFileRequest request) {
        try {
            fileStorage.delete(request.FilePath());
            return ResponseEntity.noContent().build();
        } catch (Exception ex) {
            logService.insertLog("Files", "Delete", String.valueOf(ex.getMessage()));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
