package com.icmtools.shared.excel.application.services;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ExcelService {

    private final Path baseDirectory;

    public ExcelService(
            @Value("${icm.file-upload.directory}") String directory
    ) {
        this.baseDirectory = Path.of(directory)
                .toAbsolutePath()
                .normalize();
    }


    public <T> String buildXlsx(List<T> data, String screenName) {

        String timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("ddMMyyyy_HH_mm_ss"));

        String fileName = "Resultados_" + screenName + "_" + timestamp + ".xlsx";
        String safeFileName = Paths.get(fileName).getFileName().toString();

        Path filePath = baseDirectory.resolve(safeFileName);

        try {

            try (Workbook workbook = new XSSFWorkbook()) {

                Sheet sheet = workbook.createSheet("Resultados");

                if (data != null && !data.isEmpty()) {

                    Class<?> clazz = data.get(0).getClass();
                    Field[] fields = clazz.getDeclaredFields();

                    // Encabezados
                    Row header = sheet.createRow(0);

                    for (int i = 0; i < fields.length; i++) {
                        Cell cell = header.createCell(i);
                        cell.setCellValue(fields[i].getName());
                    }

                    // Datos
                    for (int i = 0; i < data.size(); i++) {

                        Row row = sheet.createRow(i + 1);
                        T item = data.get(i);

                        for (int j = 0; j < fields.length; j++) {

                            Field field = fields[j];
                            field.setAccessible(true);

                            Object value = field.get(item);

                            Cell cell = row.createCell(j);
                            cell.setCellValue(
                                    value != null ? value.toString() : ""
                            );
                        }
                    }

                    // Ajustar ancho de columnas
                    for (int i = 0; i < fields.length; i++) {
                        sheet.autoSizeColumn(i);
                    }
                }

                try (OutputStream outputStream = Files.newOutputStream(filePath)) {
                    workbook.write(outputStream);
                }
            }

            return filePath.toAbsolutePath().toString();

        } catch (Exception e) {
            throw new RuntimeException("Error al generar el archivo Excel.", e);
        }
    }
}