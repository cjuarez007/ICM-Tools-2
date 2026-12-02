package com.icmtools.files.controllers;

import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.services.FileService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

final class SessionUploadFiles extends FileService {
    private final Path directory;
    private final String email;

    SessionUploadFiles(FileClass files, String root, String module, String email) {
        super(files, root);
        this.directory = Path.of(root).resolve(module);
        this.email = email;
    }

    static boolean appliesTo(String module) {
        return "Enfoque".equalsIgnoreCase(module) || "TiendasGanadoras".equalsIgnoreCase(module);
    }

    // validate() de dev llama a este metodo sin correo; nunca buscar por extension sola.
    @Override
    public Object[][] getExcelArray(String module, String extension, String unused, boolean duplicates) throws IOException {
        return super.getExcelArray(module, extension, email, duplicates);
    }

    @Override
    public Map<String, Object> checkExists(CheckFileRequest request) throws IOException {
        String extension = request.extension() == null ? "" : request.extension().trim().toLowerCase(Locale.ROOT);
        if (!extension.startsWith(".")) {
            extension = "." + extension;
        }
        if (!extension.equals(".csv") && !extension.equals(".xlsx")) {
            return Map.of("d", false, "m", "Parámetros Módulo o Extensión no permitidos.");
        }
        Path file = directory.resolve(email + extension);
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            return Map.of("d", false, "m", "No se pudo cargar el documento porque no existe en la carpeta del servidor, vuelva a intentar la carga.");
        }
        if (extension.equals(".csv")) {
            try (var reader = Files.newBufferedReader(file)) {
                String firstLine = reader.readLine();
                if (firstLine != null && !firstLine.contains(",")) {
                    return Map.of("d", "<table><tr><td>Delimitador incorrecto</td><td>El archivo CSV debe estar delimitado por comas (,).</td></tr></table>");
                }
            } catch (IOException ex) {
                return Map.of("d", "<table><tr><td>Error de lectura</td><td>No se pudo leer el archivo CSV para validación.</td></tr></table>");
            }
        }
        return Map.of("d", true);
    }
}
