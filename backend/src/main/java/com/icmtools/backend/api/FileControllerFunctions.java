package com.icmtools.backend.api;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Funciones reutilizables para leer, procesar y generar archivos.
 * Esta clase no contiene endpoints HTTP.
 */
public class FileControllerFunctions {

    private final Path uploadRoot;

    public FileControllerFunctions() {
        this(Path.of("UploadedFiles").toAbsolutePath().normalize());
    }

    public FileControllerFunctions(Path uploadRoot) {
        this.uploadRoot = uploadRoot.toAbsolutePath().normalize();
    }

    public String[] quitarAcentos(String[] textos) {
        if (textos == null) {
            return null;
        }

        String[] resultado = new String[textos.length];
        for (int i = 0; i < textos.length; i++) {
            resultado[i] = quitarAcentos(textos[i]);
        }
        return resultado;
    }

    public String quitarAcentos(String texto) {
        if (texto == null || texto.isEmpty()) {
            return texto;
        }

        String sinCaracteresNoLatin1 = texto.replaceAll("[^\\u0020-\\u007E\\u00A0-\\u00FF]", "");
        String normalizado = Normalizer.normalize(sinCaracteresNoLatin1, Normalizer.Form.NFD);

        StringBuilder resultado = new StringBuilder();
        for (int i = 0; i < normalizado.length(); i++) {
            char caracter = normalizado.charAt(i);
            if (Character.getType(caracter) != Character.NON_SPACING_MARK) {
                resultado.append(caracter);
            }
        }

        return Normalizer.normalize(resultado.toString(), Normalizer.Form.NFC);
    }

    public Object[][] getExcelArray(String modulo, String extension) throws IOException {
        return getExcelArray(modulo, extension, null, false);
    }

    public Object[][] getExcelArray(String modulo, String extension,
                                    boolean allowDuplicateEntries) throws IOException {
        return getExcelArray(modulo, extension, null, allowDuplicateEntries);
    }

    public Object[][] getExcelArray(String modulo, String extension, String usuario,
                                    boolean allowDuplicateEntries) throws IOException {
        String safeModulo = limpiarNombreDirectorio(modulo);
        String safeExtension = obtenerExtension(extension);

        if (!safeExtension.equals(".csv") && !safeExtension.equals(".xlsx")) {
            return null;
        }

        Path directory = uploadRoot.resolve(safeModulo).normalize();
        if (!directory.startsWith(uploadRoot) || !Files.isDirectory(directory)) {
            return null;
        }

        Path file = buscarArchivo(directory, usuario, safeExtension);
        if (file == null) {
            return null;
        }

        Object[][] result = safeExtension.equals(".csv")
                ? getCSVArray(file)
                : getExcelArray(file);

        if (result == null || allowDuplicateEntries) {
            return result;
        }
        return deleteDoppelganger(result);
    }

    public Object[][] getExcelArray(Path filePath) throws IOException {
        if (filePath == null || !Files.isRegularFile(filePath)) {
            return null;
        }

        List<String[]> dataRows = readXlsx(filePath);
        if (dataRows.isEmpty()) {
            return null;
        }

        int numCols = dataRows.stream().mapToInt(row -> row.length).max().orElse(0);
        numCols = Math.max(numCols, 3);

        Object[][] result = new Object[dataRows.size()][numCols];
        for (int i = 0; i < dataRows.size(); i++) {
            String[] row = dataRows.get(i);
            for (int j = 0; j < numCols; j++) {
                result[i][j] = j < row.length ? row[j] : null;
            }
        }
        return result;
    }

    public Object[][] getCSVArray(String filePath) throws IOException {
        return getCSVArray(Path.of(filePath));
    }

    public Object[][] getCSVArray(Path filePath) throws IOException {
        if (filePath == null || !Files.isRegularFile(filePath)) {
            return null;
        }

        byte[] bytes = Files.readAllBytes(filePath);
        Charset charset = looksLikeUtf8(bytes)
                ? StandardCharsets.UTF_8
                : Charset.forName("windows-1252");

        List<String[]> lines = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(filePath, charset)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                String[] fields = parseCsvLine(line);
                boolean hasContent = false;
                for (String field : fields) {
                    if (field != null && !field.trim().isEmpty()) {
                        hasContent = true;
                        break;
                    }
                }
                if (hasContent) {
                    lines.add(fields);
                }
            }
        }

        if (lines.isEmpty()) {
            return null;
        }

        int numCols = lines.stream().mapToInt(row -> row.length).max().orElse(0);
        Object[][] result = new Object[lines.size()][numCols];
        for (int i = 0; i < lines.size(); i++) {
            String[] row = lines.get(i);
            for (int j = 0; j < numCols; j++) {
                result[i][j] = j < row.length ? row[j] : null;
            }
        }
        return result;
    }

    public Object[][] getChunkArray(String filePath) throws IOException {
        return getCSVArray(filePath);
    }

    public Object[][] getChunkArray(Path filePath) throws IOException {
        return getCSVArray(filePath);
    }

    public String buildXlsx(Object[][] data, String screenName) throws IOException {
        if (data == null) {
            throw new IllegalArgumentException("Los datos no pueden ser nulos.");
        }

        String timestamp = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("ddMMyyyy_HH_mm_ss"));
        String safeScreenName = getSafeFileName(screenName == null
                ? "Resultados"
                : screenName);
        String fileName = "Resultados_" + safeScreenName + "_" + timestamp + ".xlsx";

        Files.createDirectories(uploadRoot);
        Path filePath = uploadRoot.resolve(getSafeFileName(fileName)).normalize();
        if (!filePath.startsWith(uploadRoot)) {
            throw new IOException("Ruta de salida no válida.");
        }

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Resultados");

            for (int i = 0; i < data.length; i++) {
                Row row = sheet.createRow(i);
                Object[] rowData = data[i];
                if (rowData == null) {
                    continue;
                }

                for (int j = 0; j < rowData.length; j++) {
                    Object value = rowData[j];
                    if (value == null) {
                        continue;
                    }

                    if (value instanceof Number number) {
                        row.createCell(j).setCellValue(number.doubleValue());
                    } else if (value instanceof Boolean bool) {
                        row.createCell(j).setCellValue(bool);
                    } else {
                        row.createCell(j).setCellValue(value.toString());
                    }
                }
            }

            for (int i = 0; i < (data.length == 0 ? 0 : data[0].length); i++) {
                sheet.autoSizeColumn(i);
            }

            try (var output = Files.newOutputStream(filePath,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                workbook.write(output);
            }
        }

        return filePath.toString();
    }

    /**
     * Genera un xlsx a partir de filas clave/valor (como las regresadas por las
     * funciones de PostgreSQL); la fila 0 es el encabezado con las claves.
     */
    public String buildXlsx(List<Map<String, Object>> rows, String screenName) throws IOException {
        List<Map<String, Object>> safeRows = rows == null ? List.of() : rows;
        List<String> columns = safeRows.isEmpty()
                ? List.of()
                : new ArrayList<>(safeRows.get(0).keySet());

        Object[][] data = new Object[safeRows.size() + 1][Math.max(columns.size(), 1)];
        for (int col = 0; col < columns.size(); col++) {
            data[0][col] = columns.get(col);
        }
        for (int row = 0; row < safeRows.size(); row++) {
            Map<String, Object> rowData = safeRows.get(row);
            for (int col = 0; col < columns.size(); col++) {
                data[row + 1][col] = rowData.get(columns.get(col));
            }
        }
        return buildXlsx(data, screenName);
    }

    /** Regresa el archivo cargado para el modulo y extension indicados, o null si no existe. */
    public Path findUploadedFile(String modulo, String extension) throws IOException {
        String safeModulo = limpiarNombreDirectorio(modulo);
        String safeExtension = obtenerExtension(extension);

        Path directory = uploadRoot.resolve(safeModulo).normalize();
        if (!directory.startsWith(uploadRoot) || !Files.isDirectory(directory)) {
            return null;
        }
        return buscarArchivo(directory, null, safeExtension);
    }

    public String getSafeFileName(String fileName) {
        if (fileName == null) {
            return "";
        }

        String safe = fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        return safe.replace("..", "_");
    }

    public Object[][] deleteDoppelganger(Object[][] biArray) {
        if (biArray == null || biArray.length == 0) {
            return biArray;
        }

        Map<String, Object[]> uniqueRows = new LinkedHashMap<>();
        for (Object[] row : biArray) {
            if (row == null) {
                continue;
            }
            uniqueRows.putIfAbsent(rowKey(row), row);
        }

        Object[][] result = new Object[uniqueRows.size()][];
        int rowIndex = 0;
        for (Object[] row : uniqueRows.values()) {
            result[rowIndex++] = row;
        }
        return result;
    }

    private List<String[]> readXlsx(Path filePath) throws IOException {
        List<String[]> rows = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(filePath.toFile())) {
            Sheet sheet = workbook.getNumberOfSheets() == 0
                    ? null
                    : workbook.getSheetAt(0);
            if (sheet == null) {
                return rows;
            }

            DataFormatter formatter = new DataFormatter();
            int numCols = 0;
            for (Row row : sheet) {
                if (row != null) {
                    numCols = Math.max(numCols, row.getLastCellNum());
                }
            }

            for (Row row : sheet) {
                if (row == null) {
                    continue;
                }

                String[] values = new String[Math.max(numCols, 1)];
                boolean hasValue = false;
                for (int i = 0; i < values.length; i++) {
                    Cell cell = row.getCell(i);
                    boolean numeric = cell != null && (cell.getCellType() == CellType.NUMERIC
                            || (cell.getCellType() == CellType.FORMULA
                            && cell.getCachedFormulaResultType() == CellType.NUMERIC));
                    String formatted = numeric && DateUtil.isCellDateFormatted(cell)
                            ? cell.getLocalDateTimeCellValue().toLocalDate()
                                    .format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                            : formatter.formatCellValue(cell);
                    values[i] = formatted == null ? "" : formatted;
                    if (!values[i].isBlank()) {
                        hasValue = true;
                    }
                }

                if (hasValue) {
                    rows.add(values);
                }
            }
        }
        return rows;
    }

    private Path buscarArchivo(Path directory, String usuario,
                               String extension) throws IOException {
        try (var files = Files.list(directory)) {
            if (usuario != null && !usuario.isBlank()) {
                String safeUser = getSafeFileName(usuario);
                Path userFile = directory.resolve(safeUser + extension).normalize();
                if (Files.isRegularFile(userFile)) {
                    return userFile;
                }
            }

            Path uploadedFile = directory.resolve(directory.getFileName().toString() + extension);
            if (Files.isRegularFile(uploadedFile)) {
                return uploadedFile;
            }

            return files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT)
                            .endsWith(extension))
                    .findFirst()
                    .orElse(null);
        }
    }

    private String limpiarNombreDirectorio(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("..", "")
                .replace("\\", "")
                .replace("/", "")
                .replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private String obtenerExtension(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }

        String extension = value.trim().toLowerCase(Locale.ROOT);
        if (!extension.startsWith(".")) {
            extension = "." + extension;
        }
        return extension;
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
            StandardCharsets.UTF_8.newDecoder()
                    .decode(java.nio.ByteBuffer.wrap(bytes));
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private String rowKey(Object[] row) {
        StringBuilder key = new StringBuilder();
        for (Object value : row) {
            key.append(value == null ? "" : value.toString()).append('\u001f');
        }
        return key.toString();
    }
}
