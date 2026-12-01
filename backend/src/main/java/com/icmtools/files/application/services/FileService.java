package com.icmtools.files.application.services;

import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.dto.DeleteFileRequest;
import com.icmtools.files.application.dto.ValidateFileRequest;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpSession;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class FileService {

    private final FileClass fileClass;
    private final Path uploadRoot;

    public FileService(FileClass fileClass,
            @Value("${app.uploaded-files-dir:./UploadedFiles}") String uploadedFilesDirectory) {
        this.fileClass = fileClass;
        this.uploadRoot = Path.of(uploadedFilesDirectory).toAbsolutePath().normalize();
    }

    public Map<String, Object> upload(MultipartFile file, String fileType) throws IOException {
        if (file == null || file.isEmpty()) {
            return Map.of("d", false, "m", "No se recibió ningún archivo.");
        }
        String module = sanitizeModule(fileType);
        if (module == null) {
            return Map.of("d", false, "m", "Parámetros Módulo o Extensión no permitidos.");
        }
        int maxSizeMb = "Enfoque".equals(module) ? 100 : 10;
        if (file.getSize() > maxSizeMb * 1024L * 1024L) {
            return Map.of("d", false, "m", "El archivo supera el límite de " + maxSizeMb + " MB.");
        }
        String original = file.getOriginalFilename();
        int dot = original == null ? -1 : original.lastIndexOf('.');
        String extension = dot < 0 ? null : sanitizeExtension(original.substring(dot));
        if (extension == null) {
            return Map.of("d", false, "m", "Tipo de archivo inválido (Solo .xlsx y .csv).");
        }
        Path directory = uploadRoot.resolve(module).normalize();
        fileClass.saveUploadedFile(file, directory.toString(), module);
        return Map.of("d", true, "m", module + extension);
    }

    public Map<String, Object> checkExists(CheckFileRequest request) throws IOException {
        if (request == null || blank(request.fileType()) || blank(request.extension())) {
            return Map.of("d", false, "m", "Parámetros Módulo o Extensión no permitidos.");
        }

        String module = sanitizeModule(request.fileType());
        String extension = sanitizeExtension(request.extension());
        if (module == null || extension == null) {
            return Map.of("d", false, "m", "Parámetros Módulo o Extensión no permitidos.");
        }

        Path directory = resolveInsideUploadRoot(uploadRoot.resolve(module));
        if (directory == null) {
            return Map.of("d", false, "m", "Intento de Path Traversal bloqueado.");
        }

        Path file = findFile(directory, extension);
        if (file == null) {
            return Map.of("d", false,
                    "m", "No se pudo cargar el documento porque no existe en la carpeta del servidor, vuelva a intentar la carga.");
        }

        if (".csv".equals(extension)) {
            try {
                String firstLine = Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                        .findFirst().orElse(null);
                if (firstLine != null && !firstLine.contains(",")) {
                    return validationError("<tr><td>Delimitador incorrecto</td><td>El archivo CSV debe estar delimitado por comas (,).</td></tr>");
                }
            } catch (IOException ex) {
                return validationError("<tr><td>Error de lectura</td><td>No se pudo leer el archivo CSV para validación.</td></tr>");
            }
        }

        return Map.of("d", true);
    }

    public Map<String, Object> validate(ValidateFileRequest request) throws IOException {
        if (request == null) {
            return validationError("<tr><td>Solicitud inválida</td><td>Los datos de validación no fueron enviados.</td></tr>");
        }
        if (request.columns() == null || request.types() == null) {
            return validationError("<tr><td>Configuración inválida</td><td>Se requieren columnas y tipos esperados.</td></tr>");
        }

        Object[][] excelArray = getExcelArray(request.fileType(), request.extension(),
                null, Boolean.TRUE.equals(request.allowDuplicateEntries()));
        if (excelArray == null || excelArray.length == 0) {
            return validationError("<tr><td>Archivo vacío</td><td>El archivo está vacío.</td></tr>");
        }

        int usedRows = excelArray.length;
        int usedColumns = excelArray[0].length;

        if (usedColumns != request.columns().length) {
            return validationError("<tr><td>Cantidad incorrecta de columnas</td><td>El archivo contiene "
                    + usedColumns + " columnas, por favor corrija a "
                    + request.columns().length + " columnas: <b>"
                    + String.join(", ", request.columns())
                    + "</b>, y vuelva a intentar la carga.</td></tr>");
        }

        String[] realColumns = new String[usedColumns];
        for (int column = 0; column < usedColumns; column++) {
            Object value = excelArray[0][column];
            realColumns[column] = value == null ? "" : value.toString();
        }

        String[] normalizedReal = quitarAcentos(realColumns);
        String[] normalizedExpected = quitarAcentos(request.columns());
        for (int column = 0; column < usedColumns; column++) {
            String real = normalizedReal[column].trim().toLowerCase(Locale.ROOT);
            String expected = normalizedExpected[column].trim().toLowerCase(Locale.ROOT);
            if (!real.equals(expected)) {
                return validationError("<tr><td>Nombres de columnas incorrectos</td><td>El archivo no contiene los nombres de columnas correctos, por favor corrija a los títulos esperados: <b>"
                        + String.join(", ", request.columns())
                        + "</b>, y vuelva a intentar la carga.</td></tr>");
            }
        }

        StringBuilder errors = new StringBuilder();
        errors.append(validateTypes(excelArray, request));

        if (!errors.isEmpty()) {
            return validationError(errors.toString());
        }

        errors.append(validateRequiredCells(excelArray, request));
        if (!errors.isEmpty()) {
            return validationError(errors.toString());
        }

        return Map.of("d", true);
    }

    public Map<String, Object> delete(DeleteFileRequest request) throws IOException {
        if (request == null || blank(request.filePath())) {
            return Map.of("d", false);
        }

        String fileName;
        try {
            fileName = fileClass.getSafeFileName(Path.of(request.filePath()).getFileName().toString());
        } catch (IllegalArgumentException ex) {
            return Map.of("d", false);
        }

        boolean deleted = false;
        try (var files = Files.walk(uploadRoot)) {
            var matches = files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().equals(fileName))
                    .toList();
            for (Path file : matches) {
                Files.deleteIfExists(file);
                deleted = true;
            }
        }
        return Map.of("d", deleted);
    }

    public Map<String, Object> deleteAll(DeleteFileRequest request) throws IOException {
        if (request == null || blank(request.filePath())) {
            return Map.of("d", false);
        }

        String safeFolder = sanitizeModule(request.filePath());
        if (safeFolder == null) {
            return Map.of("d", false);
        }

        Path directory = resolveInsideUploadRoot(uploadRoot.resolve(safeFolder));
        if (directory == null || !Files.isDirectory(directory)) {
            return Map.of("d", true);
        }

        try (var files = Files.list(directory)) {
            for (Path path : files.filter(Files::isRegularFile).toList()) {
                Files.deleteIfExists(path);
            }
        }
        return Map.of("d", true);
    }

    public Path findDownload(String filename) throws IOException {
        if (blank(filename) || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return null;
        }

        String safeName = fileClass.getSafeFileName(filename);
        try (var files = Files.walk(uploadRoot)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().equals(safeName))
                    .findFirst().orElse(null);
        }
    }

    public Object[][] getExcelArray(String module, String extension,
                                    String userEmail, boolean allowDuplicateEntries) throws IOException {
        String safeModule = sanitizeModule(module);
        String safeExtension = sanitizeExtension(extension);
        if (safeModule == null || safeExtension == null) {
            return null;
        }

        Path directory = resolveInsideUploadRoot(uploadRoot.resolve(safeModule));
        if (directory == null || !Files.isDirectory(directory)) {
            return null;
        }

        Path file = findFile(directory, safeExtension, userEmail);
        if (file == null) {
            return null;
        }

        Object[][] result = safeExtension.equals(".csv")
                ? readCsv(file)
                : readXlsx(file);
        return allowDuplicateEntries ? result : deleteDuplicates(result);
    }

    public String[] quitarAcentos(String[] textos) {
        if (textos == null) {
            return null;
        }
        String[] result = new String[textos.length];
        for (int i = 0; i < textos.length; i++) {
            result[i] = quitarAcentos(textos[i]);
        }
        return result;
    }

    public String quitarAcentos(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String latin1 = text.replaceAll("[^\\u0020-\\u007E\\u00A0-\\u00FF]", "");
        String normalized = Normalizer.normalize(latin1, Normalizer.Form.NFD);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < normalized.length(); i++) {
            char character = normalized.charAt(i);
            if (Character.getType(character) != Character.NON_SPACING_MARK) {
                result.append(character);
            }
        }
        return Normalizer.normalize(result.toString(), Normalizer.Form.NFC);
    }

    private String validateTypes(Object[][] data, ValidateFileRequest request) {
        StringBuilder errors = new StringBuilder();
        for (int row = 1; row < data.length; row++) {
            for (int column = 0; column < request.columns().length; column++) {
                if (column >= data[row].length) {
                    continue;
                }
                Object cell = data[row][column];
                if (blank(cell)) {
                    continue;
                }

                String value = cell.toString().trim();
                String type = column < request.types().length ? request.types()[column] : "";
                String columnName = request.columns()[column];

                switch (type == null ? "" : type) {
                    case "String" -> {
                        if (value.length() > 100) {
                            errors.append(typeRowError(row + 1, "El IDPlaza no debe superar los 100 caracteres."));
                        }
                    }
                    case "Date", "Datetime" -> {
                        if (!isValidDate(value)) {
                            errors.append(columnRowError(row + 1, columnName,
                                    "no es una fecha válida"));
                        }
                    }
                    case "Integer" -> {
                        try {
                            Integer.parseInt(value);
                        } catch (NumberFormatException ex) {
                            errors.append(columnRowError(row + 1, columnName,
                                    "no es un número entero válido"));
                        }
                    }
                    case "Decimal" -> {
                        String decimal = value.replace("$", "").replace(" ", "").replace(',', '.');
                        try {
                            Double.parseDouble(decimal);
                        } catch (NumberFormatException ex) {
                            errors.append(columnRowError(row + 1, columnName,
                                    "no es un número decimal válido"));
                        }
                    }
                    case "Alphabetic" -> {
                        if (!value.matches("^[A-Za-z+]+$")) {
                            errors.append(columnRowError(row + 1, columnName,
                                    "debe contener solo letras"));
                        }
                    }
                    default -> {
                    }
                }
            }
        }
        return errors.toString();
    }

    private String validateRequiredCells(Object[][] data, ValidateFileRequest request) {
        StringBuilder errors = new StringBuilder();
        boolean allowSomeNulls = request.nulleableColumns() != null;

        for (int row = 1; row < data.length; row++) {
            boolean hasData = false;
            boolean hasEmptyRequired = false;
            List<String> emptyColumns = new ArrayList<>();

            for (int column = 0; column < request.columns().length; column++) {
                Object cell = column < data[row].length ? data[row][column] : null;
                boolean nullable = allowSomeNulls
                        && column < request.nulleableColumns().length
                        && "NULL".equalsIgnoreCase(request.nulleableColumns()[column]);

                if (blank(cell)) {
                    if (!nullable) {
                        hasEmptyRequired = true;
                        emptyColumns.add(request.columns()[column]);
                    }
                } else {
                    hasData = true;
                }
            }

            if (hasData && hasEmptyRequired) {
                if (allowSomeNulls) {
                    errors.append("<tr><td>Datos incompletos en Fila #")
                            .append(row).append("</td><td>La fila contiene celda(s) vacía(s): ")
                            .append(escapeHtml(String.join(", ", emptyColumns)))
                            .append("</td></tr>");
                } else {
                    errors.append("<tr><td>Datos incompletos en Fila #")
                            .append(row)
                            .append("</td><td>La fila debe tener todas sus celdas con información o estar completamente vacía.</td></tr>");
                }
            }
        }
        return errors.toString();
    }

    private Object[][] readCsv(Path file) throws IOException {
        Charset charset = StandardCharsets.UTF_8;
        byte[] bytes = Files.readAllBytes(file);
        if (!looksLikeUtf8(bytes)) {
            charset = Charset.forName("windows-1252");
        }

        List<String[]> lines = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file, charset)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    lines.add(parseCsvLine(line));
                }
            }
        }

        if (lines.isEmpty()) {
            return null;
        }

        int columns = lines.stream().mapToInt(row -> row.length).max().orElse(0);
        Object[][] result = new Object[lines.size()][columns];
        for (int row = 0; row < lines.size(); row++) {
            for (int column = 0; column < columns; column++) {
                result[row][column] = column < lines.get(row).length
                        ? lines.get(row)[column] : null;
            }
        }
        return result;
    }

    private Object[][] readXlsx(Path file) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(file.toFile())) {
            Sheet sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
            if (sheet == null) {
                return null;
            }

            DataFormatter formatter = new DataFormatter();
            int columns = 0;
            for (Row row : sheet) {
                if (row != null) {
                    columns = Math.max(columns, row.getLastCellNum());
                }
            }

            for (Row row : sheet) {
                if (row == null) {
                    continue;
                }
                String[] values = new String[Math.max(columns, 3)];
                boolean hasValue = false;
                for (int column = 0; column < values.length; column++) {
                    Cell cell = row.getCell(column);
                    boolean numeric = cell != null && (cell.getCellType() == CellType.NUMERIC
                            || (cell.getCellType() == CellType.FORMULA
                            && cell.getCachedFormulaResultType() == CellType.NUMERIC));
                    String formatted = numeric && DateUtil.isCellDateFormatted(cell)
                            ? cell.getLocalDateTimeCellValue().toLocalDate()
                                    .format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                            : formatter.formatCellValue(cell);
                    values[column] = formatted == null ? "" : formatted;
                    if (!values[column].isBlank()) {
                        hasValue = true;
                    }
                }
                if (hasValue) {
                    rows.add(values);
                }
            }
        }

        if (rows.isEmpty()) {
            return null;
        }

        Object[][] result = new Object[rows.size()][];
        for (int row = 0; row < rows.size(); row++) {
            result[row] = rows.get(row);
        }
        return result;
    }

    private Object[][] deleteDuplicates(Object[][] data) {
        if (data == null || data.length == 0) {
            return data;
        }
        Map<String, Object[]> unique = new LinkedHashMap<>();
        for (Object[] row : data) {
            unique.putIfAbsent(rowKey(row), row);
        }
        return unique.values().toArray(Object[][]::new);
    }

    private Path findFile(Path directory, String extension) throws IOException {
        return findFile(directory, extension, null);
    }

    private Path findFile(Path directory, String extension, String userEmail) throws IOException {
        if (!Files.isDirectory(directory)) {
            return null;
        }

        Path moduleFile = directory.resolve(directory.getFileName().toString() + extension);
        if (blank(userEmail) && Files.isRegularFile(moduleFile, LinkOption.NOFOLLOW_LINKS)) {
            return moduleFile;
        }

        String email = userEmail != null && !userEmail.isBlank() ? userEmail : sessionEmail();
        if (!blank(email)) {
            try {
                String safeEmail = fileClass.getSafeFileName(email);
                Path emailFile = directory.resolve(safeEmail + extension).normalize();
                if (Files.isRegularFile(emailFile, LinkOption.NOFOLLOW_LINKS)) {
                    return emailFile;
                }
            } catch (IllegalArgumentException ignored) {
            }
        }

        if (Files.isRegularFile(moduleFile, LinkOption.NOFOLLOW_LINKS)) {
            return moduleFile;
        }

        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(extension))
                    .findFirst().orElse(null);
        }
    }

    private String sessionEmail() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return null;
        }
        HttpSession session = servletAttributes.getRequest().getSession(false);
        if (session == null) {
            return null;
        }
        Object user = session.getAttribute("User");
        return user instanceof User appUser ? appUser.getEmail() : null;
    }

    private String sanitizeModule(String value) {
        if (blank(value) || value.contains("..") || value.contains("/") || value.contains("\\")) {
            return null;
        }
        String safe = value.replaceAll("[^a-zA-Z0-9_-]", "_");
        return safe.isBlank() ? null : safe;
    }

    private String sanitizeExtension(String value) {
        if (blank(value)) {
            return null;
        }
        String extension = value.trim().toLowerCase(Locale.ROOT);
        if (!extension.startsWith(".")) {
            extension = "." + extension;
        }
        return extension.equals(".csv") || extension.equals(".xlsx") ? extension : null;
    }

    private Path resolveInsideUploadRoot(Path candidate) {
        Path resolved = candidate.toAbsolutePath().normalize();
        return resolved.startsWith(uploadRoot) ? resolved : null;
    }

    private String[] parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char character = line.charAt(i);
            if (character == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    value.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (character == ',' && !quoted) {
                values.add(value.toString().trim());
                value.setLength(0);
            } else {
                value.append(character);
            }
        }
        values.add(value.toString().trim());
        return values.toArray(String[]::new);
    }

    private boolean looksLikeUtf8(byte[] bytes) {
        try {
            StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes));
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean isValidDate(String value) {
        for (String pattern : new String[]{"dd/MM/uuuu", "dd-MM-uuuu", "uuuu-MM-dd", "uuuu/MM/dd"}) {
            try {
                LocalDate.parse(value, DateTimeFormatter.ofPattern(pattern, Locale.ROOT)
                        .withResolverStyle(ResolverStyle.STRICT));
                return true;
            } catch (DateTimeParseException ignored) {
            }
        }
        return false;
    }

    private Map<String, Object> validationError(String errors) {
        return Map.of("d", "<table>" + errors + "</table>");
    }

    private String typeRowError(int row, String message) {
        return "<tr><td>Formato incorrecto en Fila #" + row
                + "</td><td>" + escapeHtml(message) + "</td></tr>";
    }

    private String columnRowError(int row, String columnName, String message) {
        return "<tr><td>Formato incorrecto en Fila #" + row
                + "</td><td>El valor en la columna <strong>"
                + escapeHtml(columnName) + "</strong> " + escapeHtml(message)
                + ".</td></tr>";
    }

    private String rowKey(Object[] row) {
        StringBuilder key = new StringBuilder();
        for (Object value : row) {
            key.append(value == null ? "" : value.toString()).append('\u001f');
        }
        return key.toString();
    }

    private boolean blank(Object value) {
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

    public String buildXlsx(Object[][] data, String screenName) throws IOException {
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Los datos no pueden estar vacíos.");
        }

        String timestamp = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("ddMMyyyy_HH_mm_ss"));
        String safeScreenName = fileClass.getSafeFileName(screenName == null ? "Resultados" : screenName);
        String fileName = fileClass.getSafeFileName("Resultados_" + safeScreenName + "_" + timestamp + ".xlsx");

        Files.createDirectories(uploadRoot);
        Path filePath = uploadRoot.resolve(fileName).normalize();
        if (!filePath.startsWith(uploadRoot)) {
            throw new IOException("Ruta de archivo no permitida.");
        }

        writeWorkbook(data, filePath);
        return filePath.toString();
    }

    public String buildXlsx(Object[][] data) throws IOException {
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Los datos no pueden estar vacíos.");
        }

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        int hour12 = now.getHour() % 12 == 0 ? 12 : now.getHour() % 12;
        String hour = hour12 + (now.getHour() < 12 ? "AM" : "PM");
        String fileName = fileClass.getSafeFileName(
                "Log-CargaExcepciones" + now.getMonthValue() + "-" + now.getDayOfMonth()
                        + "-" + now.getYear() + "_" + hour + ".xlsx");

        Path basePath = java.nio.file.Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize();
        Path filePath = basePath.resolve(fileName).normalize();
        if (!filePath.startsWith(basePath)) {
            throw new IOException("Ruta temporal no permitida.");
        }

        writeWorkbook(data, filePath);
        return filePath.toString();
    }

    private void writeWorkbook(Object[][] data, Path filePath) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Resultados");

            for (int rowIndex = 0; rowIndex < data.length; rowIndex++) {
                Row row = sheet.createRow(rowIndex);
                Object[] values = data[rowIndex];
                if (values == null) {
                    continue;
                }

                for (int columnIndex = 0; columnIndex < values.length; columnIndex++) {
                    Object value = values[columnIndex];
                    if (value == null) {
                        continue;
                    }

                    if (value instanceof Number number) {
                        row.createCell(columnIndex).setCellValue(number.doubleValue());
                    } else if (value instanceof Boolean bool) {
                        row.createCell(columnIndex).setCellValue(bool);
                    } else {
                        row.createCell(columnIndex).setCellValue(value.toString());
                    }
                }
            }

            int columnCount = data[0] == null ? 0 : data[0].length;
            for (int columnIndex = 0; columnIndex < columnCount; columnIndex++) {
                sheet.autoSizeColumn(columnIndex);
            }

            try (var output = Files.newOutputStream(filePath,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.TRUNCATE_EXISTING,
                    java.nio.file.StandardOpenOption.WRITE)) {
                workbook.write(output);
            }
        }
    }

    // TODO: Integracion de autenticacion pendiente. La resolucion del email desde la
    // sesion "User" es temporal y debe ser sustituida por el usuario autenticado oficial.
}
