package com.icmtools.backend.customservice;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class FileClass {

    public String getNormalizePath(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return null;
        }

        String raw = filePath.replace('\\', java.io.File.separatorChar)
                .replace('/', java.io.File.separatorChar);
        StringBuilder rootCandidate = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char character = raw.charAt(i);
            rootCandidate.append(character != ':' && character != java.io.File.separatorChar
                    && isInvalidFileNameChar(character) ? '_' : character);
        }
        Path root = Paths.get(rootCandidate.toString()).getRoot();
        String relative = root == null ? raw : raw.substring(root.toString().length());
        List<String> clean = new ArrayList<>();
        for (String part : relative.split(Pattern.quote(java.io.File.separator))) {
            String segment = part.strip();
            if (segment.isEmpty()) {
                continue;
            }
            if (segment.equals(".") || segment.equals("..")) {
                return null;
            }
            StringBuilder sanitized = new StringBuilder();
            for (int i = 0; i < segment.length(); i++) {
                char character = segment.charAt(i);
                sanitized.append(character != ':' && isInvalidFileNameChar(character) ? '_' : character);
            }
            segment = trimTrailingDotsAndSpaces(sanitized.toString().strip());
            if (segment.isEmpty()) {
                return null;
            }
            clean.add(segment);
        }
        if (clean.isEmpty()) {
            return root == null ? null : root.toString();
        }
        String normalized = String.join(java.io.File.separator, clean);
        if (root != null) {
            normalized = root + normalized;
        }
        return normalized;
    }

    public String getSafeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("El nombre de archivo no puede estar vacio.");
        }
        String name = fileName.strip().replace("\r", "").replace("\n", "")
                .replace("../", "").replace("..\\", "");
        StringBuilder safe = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char character = name.charAt(i);
            if (!isInvalidFileNameChar(character)) {
                safe.append(character);
            }
        }
        return safe.length() > 255 ? safe.substring(0, 255) : safe.toString();
    }

    public String getSafeFilePath(String filePath) {
        Objects.requireNonNull(filePath, "La ruta no puede ser null");
        String raw = filePath.replace('\\', java.io.File.separatorChar)
                .replace('/', java.io.File.separatorChar);
        int separator = raw.lastIndexOf(java.io.File.separatorChar);
        if (separator < 0) {
            throw new IllegalArgumentException("La ruta debe incluir un directorio");
        }
        String directory = raw.substring(0, separator + 1);
        String safePath = getNormalizePath(directory);
        if (safePath == null) {
            throw new IllegalArgumentException("El directorio no es valido");
        }
        return Paths.get(safePath, getSafeFileName(raw.substring(separator + 1))).toString();
    }

    public void saveUploadedFile(MultipartFile uploadedFile, String folder, String email) throws IOException {
        Objects.requireNonNull(uploadedFile, "El archivo no puede ser null");
        Objects.requireNonNull(folder, "La carpeta no puede ser null");
        if (folder.isBlank()) {
            throw new IllegalArgumentException("La carpeta no puede estar vacia");
        }
        String originalName = Objects.requireNonNull(uploadedFile.getOriginalFilename(),
                "El archivo debe tener un nombre");
        String name = originalName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        String extension = dot >= 0 && dot < name.length() - 1
                ? name.substring(dot).strip().toLowerCase(Locale.ROOT) : "";

        if (email == null || email.isBlank() || !email.equals(getSafeFileName(email))
                || email.equals(".") || email.equals("..") || email.indexOf('/') >= 0
                || email.indexOf('\\') >= 0
                || (!extension.isEmpty() && !extension.equals(getSafeFileName(extension)))) {
            throw new IllegalArgumentException("El nombre del archivo no es valido");
        }
        Path base = Paths.get(folder).toAbsolutePath().normalize();
        Files.createDirectories(base);
        base = base.toRealPath();
        Path destination = base.resolve(email + extension).normalize();
        if (!base.equals(destination.getParent())) {
            throw new IllegalArgumentException("Ruta invalida");
        }
        try (InputStream input = uploadedFile.getInputStream();
                OutputStream output = Files.newOutputStream(destination, StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
            input.transferTo(output);
        }
    }

    private boolean isInvalidFileNameChar(char c) {
        if (c == '\0' || c == java.io.File.separatorChar) {
            return true;
        }
        return java.io.File.separatorChar == '\\' && (c < 32 || "\"<>|:*?/\\".indexOf(c) >= 0);
    }

    private String trimTrailingDotsAndSpaces(String value) {
        int end = value.length();
        while (end > 0 && (value.charAt(end - 1) == '.' || value.charAt(end - 1) == ' ')) {
            end--;
        }
        return value.substring(0, end);
    }
}
