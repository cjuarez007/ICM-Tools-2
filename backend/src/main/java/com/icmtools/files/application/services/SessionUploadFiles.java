package com.icmtools.files.application.services;

import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.dto.CheckFileRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

@Service
@Primary
public class SessionUploadFiles extends FileService {
    private final Path root;
    private final FileClass files;

    public SessionUploadFiles(FileClass files, @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String root) {
        super(files, root);
        this.root = Path.of(root);
        this.files = files;
    }

    private boolean appliesTo(String module) {
        return "Enfoque".equalsIgnoreCase(module) || "TiendasGanadoras".equalsIgnoreCase(module);
    }

    // validate() de dev llama a este metodo sin correo; nunca buscar por extension sola.
    @Override
    public Object[][] getExcelArray(String module, String extension, String email, boolean duplicates) throws IOException {
        if (email == null && appliesTo(module)) {
            email = sessionEmail();
        }
        return super.getExcelArray(module, extension, email, duplicates);
    }

    private String sessionEmail() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        Object value = attributes == null ? null : attributes.getAttribute("User", RequestAttributes.SCOPE_SESSION);
        if (!(value instanceof User user) || user.getEmail() == null || user.getEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere un usuario de sesion con correo");
        }
        String email = user.getEmail();
        if (!email.equals(files.getSafeFileName(email)) || email.contains("/") || email.contains("\\")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo de sesion no valido");
        }
        return email;
    }

    @Override
    public Map<String, Object> checkExists(CheckFileRequest request) throws IOException {
        if (request == null || !appliesTo(request.fileType())) {
            return super.checkExists(request);
        }
        String email = sessionEmail();
        String extension = request.extension() == null ? "" : request.extension().trim().toLowerCase(Locale.ROOT);
        if (!extension.startsWith(".")) {
            extension = "." + extension;
        }
        if (!extension.equals(".csv") && !extension.equals(".xlsx")) {
            return Map.of("d", false, "m", "Parámetros Módulo o Extensión no permitidos.");
        }
        Path file = root.resolve(request.fileType()).resolve(email + extension);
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
