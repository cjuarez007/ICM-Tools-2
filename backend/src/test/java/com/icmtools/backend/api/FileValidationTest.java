package com.icmtools.backend.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import com.icmtools.backend.customservice.FileClass;
import com.icmtools.backend.appcode.Log;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.dto.ValidateFileRequest;
import com.icmtools.files.application.services.FileService;
import com.icmtools.files.controllers.FileController;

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

        assertEquals(true, service().validate(request(".xlsx")).get("d"));
    }

    @Test
    void validatesTheUploadedFileInsteadOfAnotherFileInTheDirectory() throws Exception {
        Path directory = Files.createDirectory(root.resolve("Enfoque"));
        Files.writeString(directory.resolve("another.csv"), "incorrecto\n");
        Files.writeString(directory.resolve("Enfoque.csv"),
                "IDStore,Date,Value\nTienda,31/02/2025,Enfoque Cliente\n");
        FileService service = service();
        CheckFileRequest check = new CheckFileRequest("Enfoque", ".csv");

        assertEquals(true, service.checkExists(check).get("d"));
        Map<String, Object> response = service.validate(request(".csv"));
        assertTrue(response.get("d").toString().contains("fecha válida"));

        Files.writeString(directory.resolve("Enfoque.csv"),
                "IDStore,Date,Value\nTienda,28/02/2025,Enfoque Cliente\n");
        assertEquals(true, service.validate(request(".csv")).get("d"));
    }

    @Test
    void appliesUploadLimitsPerModule() throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("archivo.csv");
        when(file.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(new byte[] {1}));
        FileService service = service();

        when(file.getSize()).thenReturn(100L * 1024 * 1024);
        assertEquals(true, service.upload(file, "Enfoque").get("d"));
        assertTrue(Files.exists(root.resolve("Enfoque").resolve("Enfoque.csv")));
        assertEquals(false, service.upload(file, "Tiendas").get("d"));

        when(file.getSize()).thenReturn(100L * 1024 * 1024 + 1);
        assertEquals("El archivo supera el límite de 100 MB.", service.upload(file, "Enfoque").get("m"));

        when(file.getSize()).thenReturn(10L * 1024 * 1024);
        assertEquals(true, service.upload(file, "Tiendas").get("d"));
        when(file.getSize()).thenReturn(10L * 1024 * 1024 + 1);
        assertEquals("El archivo supera el límite de 10 MB.", service.upload(file, "Tiendas").get("m"));
    }

    @Test
    void migratedRoutesSupportExistingUploadAndValidationFlow() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new FileController(service(), mock(Log.class))).build();
        var file = new MockMultipartFile("file", "archivo.csv", "text/csv",
                "IDStore,Date,Value\nTienda,28/02/2025,Cliente\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mvc.perform(multipart("/api/files/upload").file(file).param("fileType", "Enfoque"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
        mvc.perform(post("/files/checkexists").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"FileType\":\"Enfoque\",\"Extension\":\".csv\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
        mvc.perform(post("/api/files/validate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"FileType\":\"Enfoque\",\"Extension\":\".csv\","
                                + "\"columns\":[\"IDStore\",\"Date\",\"Value\"],"
                                + "\"types\":[\"String\",\"Date\",\"String\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
    }

    private ValidateFileRequest request(String extension) {
        return new ValidateFileRequest("Enfoque", extension,
                new String[] {"IDStore", "Date", "Value"},
                new String[] {"String", "Date", "String"},
                new String[0], null, null, null, false);
    }

    private FileService service() {
        return new FileService(new FileClass(), root.toString());
    }
}
