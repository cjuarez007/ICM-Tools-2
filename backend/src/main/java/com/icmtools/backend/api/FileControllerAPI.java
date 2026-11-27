package com.icmtools.backend.api;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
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

import com.icmtools.backend.customservice.FileClass;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/files")
public class FileControllerAPI {

    private final FileControllerFunctions fileFunctions;
    private final Path uploadRoot;
    private final FileClass fileClass = new FileClass();

    public FileControllerAPI() {
        this(Path.of("UploadedFiles"));
    }

    FileControllerAPI(Path uploadRoot) {
        this.uploadRoot = uploadRoot.toAbsolutePath().normalize();
        this.fileFunctions = new FileControllerFunctions(this.uploadRoot);
    }

    @PostMapping("/upload")
    public Map<String, Object> uploadFile(@RequestPart("file") MultipartFile file,
                                          @RequestParam("fileType") String fileType) {
        if (file == null || file.isEmpty()) {
            return Map.of("d", false, "m", "No se recibió ningún archivo.");
        }

        String safeModulo = sanitizeModulo(fileType);
        if (safeModulo == null) {
            return Map.of("d", false, "m", "Parámetros Módulo o Extensión no permitidos.");
        }

        int maxSizeMb = "Enfoque".equals(safeModulo) ? 100 : 10;
        if (file.getSize() > maxSizeMb * 1024L * 1024L) {
            return Map.of("d", false, "m", "El archivo supera el límite de " + maxSizeMb + " MB.");
        }

        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String safeExtension = dot >= 0 ? sanitizeExtension(original.substring(dot)) : null;
        if (safeExtension == null) {
            return Map.of("d", false, "m", "Tipo de archivo inválido (Solo .xlsx y .csv).");
        }

        Path directory = uploadRoot.resolve(safeModulo).normalize();
        if (!directory.startsWith(uploadRoot)) {
            return Map.of("d", false, "m", "Intento de Path Traversal bloqueado.");
        }

        try {
            Path target = directory.resolve(safeModulo + safeExtension);
            if ("Enfoque".equals(safeModulo)) {
                fileClass.saveUploadedFile(file, directory.toString(), safeModulo);
            } else {
                Files.createDirectories(directory);
                try (var input = file.getInputStream()) {
                    Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            return Map.of("d", true, "m", target.getFileName().toString());
        } catch (IOException ex) {
            return Map.of("d", false, "m", "No se pudo guardar el archivo.");
        }
    }

    @PostMapping("/validate")
    public Map<String, Object> validateExcelFile(@RequestBody ValidateFileRequest request) {
        if (request == null) {
            return validationError("<tr><td>Solicitud inválida</td><td>Los datos de validación no fueron enviados.</td></tr>");
        }

        if (request.getColumns() == null || request.getTypes() == null) {
            return validationError("<tr><td>Configuración inválida</td><td>Se requieren columnas y tipos esperados.</td></tr>");
        }

        try {
            Object[][] excelArray = fileFunctions.getExcelArray(
                    request.getFileType(),
                    request.getExtension(),
                    request.isAllowDuplicateEntries());

            if (excelArray == null || excelArray.length == 0) {
                return validationError("<tr><td>Archivo vacío</td><td>El archivo está vacío.</td></tr>");
            }

            int usedRows = excelArray.length;
            int usedColumns = excelArray[0].length;

            if (usedColumns != request.getColumns().length) {
                return validationError("<tr><td>Cantidad incorrecta de columnas</td><td>El archivo contiene "
                        + usedColumns + " columnas, por favor corrija a "
                        + request.getColumns().length + " columnas: <b>"
                        + String.join(", ", request.getColumns())
                        + "</b>, y vuelva a intentar la carga.</td></tr>");
            }

            String[] realColumns = new String[usedColumns];
            for (int col = 0; col < usedColumns; col++) {
                Object value = excelArray[0][col];
                realColumns[col] = value == null ? "" : value.toString();
            }

            String[] normalizedRealColumns = fileFunctions.quitarAcentos(realColumns);
            String[] normalizedExpectedColumns = fileFunctions.quitarAcentos(request.getColumns());

            for (int col = 0; col < usedColumns; col++) {
                String real = normalizedRealColumns[col].trim().toLowerCase(Locale.ROOT);
                String expected = normalizedExpectedColumns[col].trim().toLowerCase(Locale.ROOT);
                if (!real.equals(expected)) {
                    return validationError("<tr><td>Nombres de columnas incorrectos</td><td>El archivo no contiene los nombres de columnas correctos, por favor corrija a los títulos esperados: <b>"
                            + String.join(", ", request.getColumns())
                            + "</b>, y vuelva a intentar la carga.</td></tr>");
                }
            }

            StringBuilder errors = new StringBuilder();

            for (int row = 1; row < usedRows; row++) {
                for (int col = 0; col < request.getColumns().length; col++) {
                    if (col >= excelArray[row].length) {
                        continue;
                    }

                    Object cellValue = excelArray[row][col];
                    if (isBlank(cellValue)) {
                        continue;
                    }

                    String value = cellValue.toString().trim();
                    String expectedType = col < request.getTypes().length
                            ? request.getTypes()[col]
                            : "";
                    String columnName = request.getColumns()[col];

                    switch (expectedType == null ? "" : expectedType) {
                        case "String":
                            if (value.length() > 100) {
                                errors.append("<tr><td>Formato incorrecto en Fila #")
                                        .append(row + 1)
                                        .append("</td><td>El IDPlaza no debe superar los 100 caracteres.</td></tr>");
                            }
                            break;
                        case "Date":
                        case "Datetime":
                            if (!isValidDate(value)) {
                                errors.append("<tr><td>Formato incorrecto en Fila #")
                                        .append(row + 1)
                                        .append("</td><td>El valor en la columna <strong>")
                                        .append(escapeHtml(columnName))
                                        .append("</strong> no es una fecha válida.</td></tr>");
                            }
                            break;
                        case "Integer":
                            try {
                                Integer.parseInt(value);
                            } catch (NumberFormatException ex) {
                                errors.append("<tr><td>Formato incorrecto en Fila #")
                                        .append(row + 1)
                                        .append("</td><td>El valor en la columna <strong>")
                                        .append(escapeHtml(columnName))
                                        .append("</strong> no es un número entero válido.</td></tr>");
                            }
                            break;
                        case "Decimal":
                            String decimalValue = value.replace("$", "").replace(" ", "").replace(',', '.');
                            try {
                                Double.parseDouble(decimalValue);
                            } catch (NumberFormatException ex) {
                                errors.append("<tr><td>Formato incorrecto en Fila #")
                                        .append(row + 1)
                                        .append("</td><td>El valor en la columna <strong>")
                                        .append(escapeHtml(columnName))
                                        .append("</strong> no es un número decimal válido.</td></tr>");
                            }
                            break;
                        case "Alphabetic":
                            if (!value.matches("^[A-Za-z+]+$")) {
                                errors.append("<tr><td>Formato incorrecto en Fila #")
                                        .append(row + 1)
                                        .append("</td><td>El valor en la columna <strong>")
                                        .append(escapeHtml(columnName))
                                        .append("</strong> debe contener solo letras.</td></tr>");
                            }
                            break;
                        default:
                            break;
                    }
                }
            }

            if (!errors.isEmpty()) {
                return validationError(errors.toString());
            }

            boolean allowSomeNulls = request.getNulleableColumns() != null;
            for (int row = 1; row < usedRows; row++) {
                boolean hasData = false;
                boolean hasEmptyRequired = false;
                StringBuilder emptyColumns = new StringBuilder();

                for (int col = 0; col < request.getColumns().length; col++) {
                    Object cellValue = col < excelArray[row].length ? excelArray[row][col] : null;
                    String columnName = request.getColumns()[col];

                    boolean nullable = false;
                    if (allowSomeNulls && col < request.getNulleableColumns().length) {
                        nullable = "NULL".equalsIgnoreCase(request.getNulleableColumns()[col]);
                    }

                    if (isBlank(cellValue)) {
                        if (!nullable) {
                            hasEmptyRequired = true;
                            if (!emptyColumns.isEmpty()) {
                                emptyColumns.append(", ");
                            }
                            emptyColumns.append(columnName);
                        }
                    } else {
                        hasData = true;
                    }
                }

                if (hasData && hasEmptyRequired) {
                    if (allowSomeNulls) {
                        errors.append("<tr><td>Datos incompletos en Fila #")
                                .append(row)
                                .append("</td><td>La fila contiene celda(s) vacía(s): ")
                                .append(escapeHtml(emptyColumns.toString()))
                                .append("</td></tr>");
                    } else {
                        errors.append("<tr><td>Datos incompletos en Fila #")
                                .append(row)
                                .append("</td><td>La fila debe tener todas sus celdas con información o estar completamente vacía.</td></tr>");
                    }
                }
            }

            if (!errors.isEmpty()) {
                return validationError(errors.toString());
            }

            return Map.of("d", true);
        } catch (IOException | IllegalArgumentException ex) {
            return Map.of("d", false, "m", "Ocurrió un error al validar el archivo: " + ex.getMessage());
        }
    }

    @PostMapping("/checkexists")
    public Map<String, Object> checkFileExists(@RequestBody CheckFileRequest request) {
        if (request == null || isBlank(request.getFileType()) || isBlank(request.getExtension())) {
            return Map.of("d", false, "m", "Parámetros Módulo o Extensión no permitidos.");
        }

        String safeModulo = sanitizeModulo(request.getFileType());
        String safeExtension = sanitizeExtension(request.getExtension());

        if (safeModulo == null || safeExtension == null) {
            return Map.of("d", false, "m", "Parámetros Módulo o Extensión no permitidos.");
        }

        Path directory = uploadRoot.resolve(safeModulo).normalize();
        if (!directory.startsWith(uploadRoot)) {
            return Map.of("d", false, "m", "Intento de Path Traversal bloqueado.");
        }

        Path file = findFile(directory, safeExtension);
        if (file == null) {
            return Map.of("d", false,
                    "m", "No se pudo cargar el documento porque no existe en la carpeta del servidor, vuelva a intentar la carga.");
        }

        if (".csv".equals(safeExtension)) {
            try {
                String firstLine = Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                        .findFirst()
                        .orElse(null);
                if (firstLine != null && !firstLine.contains(",")) {
                    return validationError("<tr><td>Delimitador incorrecto</td><td>El archivo CSV debe estar delimitado por comas (,).</td></tr>");
                }
            } catch (IOException ex) {
                return validationError("<tr><td>Error de lectura</td><td>No se pudo leer el archivo CSV para validación.</td></tr>");
            }
        }

        return Map.of("d", true);
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> downloadFile(@RequestParam String filename) {
        if (isBlank(filename) || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return ResponseEntity.badRequest().build();
        }

        String safeName = fileFunctions.getSafeFileName(filename);
        Path file;

        try (var files = Files.walk(uploadRoot)) {
            file = files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().equals(safeName))
                    .findFirst()
                    .orElse(null);
        } catch (IOException ex) {
            return ResponseEntity.internalServerError().build();
        }

        if (file == null) {
            return ResponseEntity.notFound().build();
        }

        try {
            ByteArrayResource resource = new ByteArrayResource(Files.readAllBytes(file));
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + safeName + "\"")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(resource);
        } catch (IOException ex) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @DeleteMapping("/delete")
    public Map<String, Object> deleteFileFunction(@RequestBody DeleteFunction request) {
        if (request == null || isBlank(request.getFilePath())) {
            return Map.of("d", false);
        }

        Path normalized;
        try {
            normalized = Path.of(request.getFilePath()).normalize();
        } catch (RuntimeException ex) {
            return Map.of("d", false);
        }

        String fileName = normalized.getFileName() == null
                ? ""
                : normalized.getFileName().toString();
        String safeName = fileFunctions.getSafeFileName(fileName);

        try (var files = Files.walk(uploadRoot)) {
            files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().equals(safeName))
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ex) {
            return Map.of("d", false, "m", ex.getMessage());
        }

        return Map.of("d", true);
    }

    @DeleteMapping("/deleteall")
    public Map<String, Object> deleteAllFunction(@RequestBody DeleteFunction request) {
        if (request == null || isBlank(request.getFilePath())) {
            return Map.of("d", false);
        }

        String safeFolder = sanitizeModulo(request.getFilePath());
        if (safeFolder == null) {
            return Map.of("d", false);
        }

        Path directory = uploadRoot.resolve(safeFolder).normalize();
        if (!directory.startsWith(uploadRoot) || !Files.isDirectory(directory)) {
            return Map.of("d", true);
        }

        try (var files = Files.list(directory)) {
            files.filter(Files::isRegularFile).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ex) {
            return Map.of("d", false, "m", ex.getMessage());
        }

        return Map.of("d", true);
    }

    private Map<String, Object> validationError(String errors) {
        return Map.of("d", "<table>" + errors + "</table>");
    }

    private boolean isValidDate(String value) {
        String[] patterns = {"dd/MM/uuuu", "dd-MM-uuuu", "uuuu-MM-dd", "uuuu/MM/dd"};
        for (String pattern : patterns) {
            try {
                LocalDate.parse(value,
                        DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT));
                return true;
            } catch (DateTimeParseException ignored) {
            }
        }
        return false;
    }

    private Path findFile(Path directory, String extension) {
        if (!Files.isDirectory(directory)) {
            return null;
        }

        Path uploadedFile = directory.resolve(directory.getFileName().toString() + extension);
        if (Files.isRegularFile(uploadedFile)) {
            return uploadedFile;
        }

        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT)
                            .endsWith(extension))
                    .findFirst()
                    .orElse(null);
        } catch (IOException ex) {
            return null;
        }
    }

    private String sanitizeModulo(String value) {
        if (isBlank(value) || value.contains("..") || value.contains("/") || value.contains("\\")) {
            return null;
        }
        String safe = value.replaceAll("[^a-zA-Z0-9_-]", "_");
        return safe.isBlank() ? null : safe;
    }

    private String sanitizeExtension(String value) {
        if (isBlank(value)) {
            return null;
        }
        String extension = value.trim().toLowerCase(Locale.ROOT);
        if (!extension.startsWith(".")) {
            extension = "." + extension;
        }
        return extension.equals(".csv") || extension.equals(".xlsx") ? extension : null;
    }

    private boolean isBlank(Object value) {
        return value == null || value.toString().trim().isEmpty();
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
