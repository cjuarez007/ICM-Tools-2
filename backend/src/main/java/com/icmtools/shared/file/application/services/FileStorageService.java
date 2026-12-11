package com.icmtools.shared.file.application.services;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

import com.icmtools.shared.file.application.dto.FileOperationResponse;
import com.icmtools.shared.file.infrastructure.config.FileOperationConfig;
import com.icmtools.shared.file.infrastructure.config.FileOperationRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileStorageService {

    private final Path baseDirectory;
    private final FileOperationRegistry registry;


    public FileStorageService(
            @Value("${icm.file-upload.directory}") String directory,
            FileOperationRegistry registry
    ) {
        this.baseDirectory = Path.of(directory)
                .toAbsolutePath()
                .normalize();
        this.registry = registry;

    }

    public void store(
            MultipartFile file,
            String subdirectory,
            String fileName
    ) {

        validatePathSegment(subdirectory, "Directorio");
        validatePathSegment(fileName, "Nombre de archivo");

        Path destinationDirectory = baseDirectory
                .resolve(subdirectory)
                .normalize();

        Path destination = destinationDirectory
                .resolve(fileName)
                .normalize();

        if (!destinationDirectory.startsWith(baseDirectory)
                || !destination.startsWith(destinationDirectory)) {
            throw new IllegalArgumentException("Ruta de almacenamiento inválida.");
        }

        try {
            Files.createDirectories(destinationDirectory);

            try (InputStream input = file.getInputStream()) {
                Files.copy(
                        input,
                        destination,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "No fue posible almacenar el archivo.",
                    exception
            );
        }
    }

    private void validatePathSegment(String value, String fieldName) {

        if (value == null || value.isBlank()
                || value.equals(".") || value.equals("..")
                || value.contains("/") || value.contains("\\")) {

            throw new IllegalArgumentException(
                    fieldName + " inválido."
            );
        }
    }

    public FileOperationResponse checkExists(
            String pantalla,
            String email) throws IOException {

        Optional<Path> file = findFile(pantalla, email);

        if (file.isEmpty()) {
            return new FileOperationResponse(
                    false,
                    "No se pudo cargar el documento porque no existe en la carpeta del servidor.",
                    null,
                    null
            );
        }

        if (file.get().getFileName().toString()
                .toLowerCase(Locale.ROOT).endsWith(".csv")) {

            Optional<String> error = validateCsv(file.get());

            if (error.isPresent()) {
                return validationError(error.get());
            }
        }

        return new FileOperationResponse(true, "Validación correcta.", null, null);
    }

    public void deleteFile(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(
                    "No fue posible eliminar el archivo.",
                    e
            );
        }
    }

    public Optional<Path> findFile(
            String pantalla,
            String email) throws IOException {

        FileOperationConfig config = registry.get(pantalla);

        Path destinationDirectory = baseDirectory
                .resolve(config.directory())
                .normalize();

        if (!destinationDirectory.startsWith(baseDirectory)) {
            throw new SecurityException(
                    "Ruta fuera del directorio permitido."
            );
        }

        return findLatestFile(
                destinationDirectory,
                config.extensions(),
                email
        );
    }


    public Optional<Path> findLatestFile(
            Path directory,
            Set<String> extensions,
            String email) throws IOException {

        if (!Files.isDirectory(directory)) {
            return Optional.empty();
        }

        try (var files = Files.list(directory)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(path -> extensions.stream().anyMatch(extension ->
                            path.getFileName().toString()
                                    .equalsIgnoreCase(email + extension)
                    ))
                    .max(Comparator.comparing(path -> {
                        try {
                            return Files.getLastModifiedTime(path).toMillis();
                        } catch (IOException ex) {
                            throw new UncheckedIOException(ex);
                        }
                    }));
        }
    }


    public Optional<String> validateCsv(Path file) {

        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {

            String firstLine = reader.readLine();

            if (firstLine != null && !firstLine.contains(",")) {
                return Optional.of(
                        "<tr><td>Delimitador incorrecto</td>" +
                                "<td>El archivo CSV debe estar delimitado por comas (,).</td></tr>"
                );
            }

            return Optional.empty();

        } catch (IOException ex) {
            return Optional.of(
                    "<tr><td>Error de lectura</td>" +
                            "<td>No se pudo leer el archivo CSV para validación.</td></tr>"
            );
        }
    }

    private FileOperationResponse validationError(String errors) {
        return new FileOperationResponse(
                false,
                "<table>" + errors + "</table>",
                null,
                null
        );
    }

}