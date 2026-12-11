package com.icmtools.shared.file.application.services;

import java.util.Locale;

import com.icmtools.shared.file.application.dto.FileOperationResponse;
import com.icmtools.shared.file.infrastructure.config.FileOperationConfig;
import com.icmtools.shared.file.infrastructure.config.FileOperationRegistry;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FileUploadService {

    private static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

    private final FileStorageService fileStorageService;
    private final FileOperationRegistry registry;

    public FileUploadService(
            FileStorageService fileStorageService,
            FileOperationRegistry registry) {

        this.fileStorageService = fileStorageService;
        this.registry = registry;
    }

    //metodo de carga de archivo
    public FileOperationResponse upload(
            MultipartFile file,
            String email,
            String pantalla) {

        validateFile(file);

        FileOperationConfig config = registry.get(pantalla);

        String originalName = file.getOriginalFilename();
        String fileName = getFileName(originalName);
        String extension = getExtension(fileName);

        fileStorageService.store(
                file,
                config.directory(),
                email + extension
        );

        return new FileOperationResponse(
                true,
                "Archivo cargado correctamente.",
                null,
                null
        );
    }

    private void validateFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debe seleccionar un archivo no vacío."
            );
        }

        String originalName = file.getOriginalFilename();

        if (originalName == null || originalName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nombre del archivo no es válido."
            );
        }

        String fileName = getFileName(originalName);
        String lowerName = fileName.toLowerCase(Locale.ROOT);

        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".csv")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Solo se permiten archivos CSV o XLSX."
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.CONTENT_TOO_LARGE,
                    "El archivo supera el límite de 100 MB."
            );
        }
    }

    private String getFileName(String originalName) {
        String normalizedName = originalName.replace('\\', '/');
        return normalizedName.substring(normalizedName.lastIndexOf('/') + 1);
    }

    private String getExtension(String fileName) {
        return fileName.substring(fileName.lastIndexOf('.')).toLowerCase(Locale.ROOT);
    }
}