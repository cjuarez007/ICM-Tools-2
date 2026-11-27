package com.icmtools.backend.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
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
import org.springframework.web.multipart.MultipartFile;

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

    @Test
    void appliesUploadLimitsPerModule() throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("archivo.csv");
        when(file.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(new byte[] {1}));
        FileControllerAPI api = new FileControllerAPI(root);

        when(file.getSize()).thenReturn(100L * 1024 * 1024);
        assertEquals(true, api.uploadFile(file, "Enfoque").get("d"));
        assertTrue(Files.exists(root.resolve("Enfoque").resolve("Enfoque.csv")));
        assertEquals(false, api.uploadFile(file, "Tiendas").get("d"));

        when(file.getSize()).thenReturn(100L * 1024 * 1024 + 1);
        assertEquals("El archivo supera el límite de 100 MB.", api.uploadFile(file, "Enfoque").get("m"));

        when(file.getSize()).thenReturn(10L * 1024 * 1024);
        assertEquals(true, api.uploadFile(file, "Tiendas").get("d"));
        when(file.getSize()).thenReturn(10L * 1024 * 1024 + 1);
        assertEquals("El archivo supera el límite de 10 MB.", api.uploadFile(file, "Tiendas").get("m"));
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
