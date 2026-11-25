package com.icmtools.backend.services;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.icmtools.backend.config.IcmToolsProperties;

/**
 * Equivalente al FileController del legado: guarda el archivo subido desde la
 * pagina, lo lee como matriz (GetExcelArray) y genera los Excel de salida (BuildXlsx).
 */
@Service
public class FileStorageService {

    private final IcmToolsProperties props;

    public FileStorageService(IcmToolsProperties props) {
        this.props = props;
    }

    /** Guarda el archivo subido como {fileType}{extension} en la carpeta de cargas. */
    public Path store(MultipartFile file, String fileType) throws IOException {
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String extension = dot >= 0 ? original.substring(dot).toLowerCase() : "";
        if (!extension.equals(".xlsx") && !extension.equals(".csv")) {
            throw new IllegalArgumentException("Tipo de archivo invalido (Solo .xlsx y .csv).");
        }
        Path dir = uploadDir();
        Files.createDirectories(dir);
        Path target = dir.resolve(sanitizeName(fileType) + extension);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    /**
     * Lee el archivo {fileType}{extension} y regresa una matriz de objetos donde
     * la fila 0 es el encabezado. Regresa null si el archivo no existe.
     */
    public Object[][] getExcelArray(String fileType, String extension) throws IOException {
        String ext = normalizeExtension(extension);
        Path file = uploadDir().resolve(sanitizeName(fileType) + ext);
        if (!Files.exists(file)) {
            return null;
        }
        if (ext.equals(".csv")) {
            return readCsv(file);
        }
        return readXlsx(file);
    }

    /** Genera un xlsx con las filas recibidas y regresa su ruta absoluta. */
    public String buildXlsx(List<Map<String, Object>> rows, String pantalla) throws IOException {
        Path dir = outputDir();
        Files.createDirectories(dir);
        String fileName = pantalla + "_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")) + ".xlsx";
        Path target = dir.resolve(fileName);

        try (Workbook workbook = new XSSFWorkbook(); OutputStream out = Files.newOutputStream(target)) {
            Sheet sheet = workbook.createSheet(pantalla);
            List<String> columns = new ArrayList<>(rows.isEmpty()
                    ? List.of()
                    : new LinkedHashMap<>(rows.get(0)).keySet());
            Row header = sheet.createRow(0);
            for (int c = 0; c < columns.size(); c++) {
                header.createCell(c).setCellValue(columns.get(c));
            }
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < columns.size(); c++) {
                    Object value = rows.get(r).get(columns.get(c));
                    row.createCell(c).setCellValue(value == null ? "" : String.valueOf(value));
                }
            }
            workbook.write(out);
        }
        return target.toAbsolutePath().toString();
    }

    public Path resolveOutputFile(String filename) {
        Path resolved = outputDir().resolve(Paths.get(filename).getFileName().toString()).toAbsolutePath().normalize();
        if (!resolved.startsWith(outputDir().toAbsolutePath().normalize())) {
            throw new IllegalArgumentException("Ruta de archivo invalida.");
        }
        return resolved;
    }

    public boolean delete(String filePath) throws IOException {
        Path resolved = resolveOutputFile(filePath);
        return Files.deleteIfExists(resolved);
    }

    public Path uploadDir() {
        return Paths.get(props.getFiles().getUploadDir());
    }

    public Path outputDir() {
        return Paths.get(props.getFiles().getOutputDir());
    }

    private Object[][] readXlsx(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file); Workbook workbook = new XSSFWorkbook(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            int lastRow = sheet.getLastRowNum();
            int maxColumns = 0;
            for (int r = 0; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row != null && row.getLastCellNum() > maxColumns) {
                    maxColumns = row.getLastCellNum();
                }
            }
            Object[][] array = new Object[lastRow + 1][maxColumns];
            for (int r = 0; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                for (int c = 0; c < maxColumns; c++) {
                    array[r][c] = cellValue(row.getCell(c));
                }
            }
            return array;
        }
    }

    private Object cellValue(Cell cell) {
        if (cell == null) {
            return null;
        }
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case BOOLEAN -> cell.getBooleanCellValue();
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getDateCellValue()
                    : numericValue(cell.getNumericCellValue());
            case FORMULA -> cell.getRichStringCellValue().getString();
            default -> null;
        };
    }

    private Object numericValue(double value) {
        if (value == Math.floor(value) && !Double.isInfinite(value)) {
            return (long) value;
        }
        return value;
    }

    private Object[][] readCsv(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        List<Object[]> rows = new ArrayList<>();
        int maxColumns = 0;
        for (String line : lines) {
            String[] parts = line.split(",", -1);
            maxColumns = Math.max(maxColumns, parts.length);
            rows.add(parts);
        }
        Object[][] array = new Object[rows.size()][maxColumns];
        for (int r = 0; r < rows.size(); r++) {
            Object[] row = rows.get(r);
            System.arraycopy(row, 0, array[r], 0, row.length);
        }
        return array;
    }

    private String normalizeExtension(String extension) {
        if (extension == null || extension.isBlank()) {
            return ".xlsx";
        }
        String ext = extension.toLowerCase().trim();
        return ext.startsWith(".") ? ext : "." + ext;
    }

    private String sanitizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El tipo de archivo es requerido.");
        }
        return name.replaceAll("[^A-Za-z0-9_-]", "");
    }
}
