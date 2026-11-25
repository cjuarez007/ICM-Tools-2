package com.icmtools.backend.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileValidationTest {
    @TempDir
    Path root;

    @Test
    void validatesExcelDateUsingTheTemplateFormat() throws Exception {
        Path directory = Files.createDirectory(root.resolve("Enfoque"));
        try (Workbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("IDStore");
            header.createCell(1).setCellValue("Date");
            header.createCell(2).setCellValue("Value");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("Tienda");
            var date = row.createCell(1);
            date.setCellValue(LocalDate.of(2022, 1, 28));
            CellStyle style = workbook.createCellStyle();
            style.setDataFormat((short) 14);
            date.setCellStyle(style);
            row.createCell(2).setCellValue("Enfoque Cliente");
            try (OutputStream output = Files.newOutputStream(directory.resolve("Enfoque.xlsx"))) {
                workbook.write(output);
            }
        }

        assertEquals(true, new FileControllerAPI(root).validateExcelFile(request(".xlsx")).get("d"));
    }

    @Test
    void validatesTheUploadedFileInsteadOfAnotherFileInTheDirectory() throws Exception {
        Path directory = Files.createDirectory(root.resolve("Enfoque"));
        Files.writeString(directory.resolve("another.csv"), "incorrecto\n");
        Files.writeString(directory.resolve("Enfoque.csv"),
                "IDStore,Date,Value\nTienda,31/02/2025,Enfoque Cliente\n");
        FileControllerAPI api = new FileControllerAPI(root);
        CheckFileRequest check = new CheckFileRequest();
        check.setFileType("Enfoque");
        check.setExtension(".csv");

        assertEquals(true, api.checkFileExists(check).get("d"));
        Map<String, Object> response = api.validateExcelFile(request(".csv"));
        assertTrue(response.get("d").toString().contains("fecha válida"));

        Files.writeString(directory.resolve("Enfoque.csv"),
                "IDStore,Date,Value\nTienda,28/02/2025,Enfoque Cliente\n");
        assertEquals(true, api.validateExcelFile(request(".csv")).get("d"));
    }

    private ValidateFileRequest request(String extension) {
        ValidateFileRequest request = new ValidateFileRequest();
        request.setFileType("Enfoque");
        request.setExtension(extension);
        request.setColumns(new String[] {"IDStore", "Date", "Value"});
        request.setTypes(new String[] {"String", "Date", "String"});
        request.setNulleableColumns(new String[0]);
        return request;
    }
}
