package com.icmtools.bonostransporte.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;

import javax.sql.DataSource;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.backend.customservice.PostgreService;
import com.icmtools.enfoque.services.EnfoqueService;
import com.icmtools.files.application.services.FileService;
import com.icmtools.files.controllers.FileController;
import com.icmtools.integrations.application.services.IcmTableService;
import com.icmtools.shared.queriesicm.infrastructure.QueriesICM;
import com.icmtools.shared.sanitización.SanitizacionClass;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.LoggerFactory;

class BonosTransporteUploadTest {
    @TempDir
    Path root;
    private Log log;
    private BonosTransporteController controller;
    private MockMvc mvc;
    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        log = mock(Log.class);
        FileClass fileClass = new FileClass();
        FileService files = new FileService(fileClass, root.toString());
        controller = new BonosTransporteController(mock(DataSource.class), log, mock(PostgreService.class),
                mock(SanitizacionClass.class), files, mock(QueriesICM.class), fileClass, root.toString());
        mvc = MockMvcBuilders.standaloneSetup(controller, new FileController(files, log)).build();
        User user = new User();
        user.setEmail("usuario@example.com");
        session = new MockHttpSession();
        session.setAttribute("User", user);
    }

    @Test
    void uploadsForTheSessionAndRecordsTheEvent() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "bonos.CSV", "text/csv", "A,B\n1,2".getBytes());
        mvc.perform(multipart("/bonostransporte/uploadfile").file(file))
                .andExpect(status().isUnauthorized());
        mvc.perform(multipart("/bonostransporte/uploadfile").file(file).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
        assertEquals("A,B\n1,2", Files.readString(root.resolve("BonosTransporte").resolve("usuario@example.com.csv")));
        verify(log).insertLog("Bonos Transporte", "ARCHIVO IMPORTADO", "Archivo de Bono de Transporte importado");
    }

    @Test
    void accessRequiresSessionAndReturnsItsModel() throws Exception {
        mvc.perform(get("/bonostransporte/access")).andExpect(status().isUnauthorized());
        mvc.perform(get("/bonostransporte/access").session(session)).andExpect(status().isUnauthorized());
        User user = new User();
        user.setEmail("usuario@example.com");
        user.setModel("DEBUG");
        session.setAttribute("User", user);
        mvc.perform(get("/bonostransporte/access").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.model").value("DEBUG"));
        user.setModel("FEMCOEPPRD");
        mvc.perform(get("/bonostransporte/access").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.model").value("FEMCOEPPRD"));
    }

    @Test
    void headerOnlyFilesReturnTheNoRowsMessage() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        FileClass fileClass = new FileClass();
        FileService files = new FileService(fileClass, root.toString());
        MockMvc insertMvc = MockMvcBuilders.standaloneSetup(new BonosTransporteController(
                dataSource, log, mock(PostgreService.class), new SanitizacionClass(log),
                files, mock(QueriesICM.class), fileClass, root.toString())).build();
        Path directory = Files.createDirectories(root.resolve("BonosTransporte"));
        Files.writeString(directory.resolve("usuario@example.com.csv"), "Empleado,Fecha,CCNom,Monto,Motivo\n");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var row = workbook.createSheet().createRow(0);
            String[] headers = {"Empleado", "Fecha", "CCNom", "Monto", "Motivo"};
            for (int i = 0; i < headers.length; i++) {
                row.createCell(i).setCellValue(headers[i]);
            }
            try (var output = Files.newOutputStream(directory.resolve("usuario@example.com.xlsx"))) {
                workbook.write(output);
            }
        }
        for (String extension : new String[]{".csv", ".xlsx"}) {
            insertMvc.perform(post("/bonostransporte/insertData").session(session)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"FileType\":\"BonosTransporte\",\"Extension\":\"" + extension + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.d").value("No se encontraron filas válidas para insertar."));
        }
        org.mockito.Mockito.verifyNoInteractions(dataSource);
    }

    @Test
    void validatesAndReadsExcelDatesWithoutDependingOnTheirDisplayFormat() throws Exception {
        FileClass fileClass = new FileClass();
        FileService files = new FileService(fileClass, root.toString());
        MockMvc filesMvc = MockMvcBuilders.standaloneSetup(new FileController(files, log)).build();
        Path directory = Files.createDirectories(root.resolve("BonosTransporte"));
        Path file = directory.resolve("usuario@example.com.xlsx");
        LocalDate expected = LocalDate.of(2026, 10, 26);
        for (boolean date1904 : new boolean[]{false, true}) {
            try (XSSFWorkbook workbook = new XSSFWorkbook()) {
                var workbookProperties = workbook.getCTWorkbook().isSetWorkbookPr()
                        ? workbook.getCTWorkbook().getWorkbookPr()
                        : workbook.getCTWorkbook().addNewWorkbookPr();
                workbookProperties.setDate1904(date1904);
                var sheet = workbook.createSheet();
                String[] headers = {"Empleado", "Fecha", "CCNom", "Monto", "Motivo"};
                var header = sheet.createRow(0);
                for (int i = 0; i < headers.length; i++) {
                    header.createCell(i).setCellValue(headers[i]);
                }
                String[] dateFormats = {"m/d/yy", "yyyy-mm-dd", "dd/mm/yyyy"};
                for (int i = 0; i < dateFormats.length; i++) {
                    var row = sheet.createRow(i + 1);
                    row.createCell(0).setCellValue("empleado");
                    var dateCell = row.createCell(1);
                    var style = workbook.createCellStyle();
                    style.setDataFormat(workbook.createDataFormat().getFormat(dateFormats[i]));
                    dateCell.setCellStyle(style);
                    dateCell.setCellValue(LocalDateTime.of(2026, 10, 26, 15, 30));
                    row.createCell(2).setCellValue("centro");
                    row.createCell(3).setCellValue("100");
                    row.createCell(4).setCellValue("motivo");
                }
                String[] texts = {"26/10/2026", "26-10-2026", "2026-10-26", "2026/10/26"};
                for (int i = 0; i < texts.length; i++) {
                    var row = sheet.createRow(i + 4);
                    row.createCell(0).setCellValue("empleado");
                    row.createCell(1).setCellValue(texts[i]);
                    row.createCell(2).setCellValue("centro");
                    row.createCell(3).setCellValue("100");
                    row.createCell(4).setCellValue("motivo");
                }
                try (var output = Files.newOutputStream(file)) {
                    workbook.write(output);
                }
            }
            filesMvc.perform(post("/files/validate").session(session).contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"FileType":"BonosTransporte","Extension":".xlsx",
                             "columns":["Empleado","Fecha","CCNom","Monto","Motivo"],
                             "types":["String","Date","String","Decimal","String"]}
                            """))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
            Object[][] rows = files.getExcelArray("BonosTransporte", ".xlsx", "usuario@example.com", true);
            for (int i = 1; i <= 3; i++) {
                assertEquals("2026-10-26", rows[i][1]);
            }
            for (int i = 1; i < rows.length; i++) {
                assertEquals(expected, BonosTransporteController.convertValue(rows[i][1], Types.DATE));
            }
            Path otherDirectory = Files.createDirectories(root.resolve("TiendasGanadoras"));
            Files.copy(file, otherDirectory.resolve("usuario@example.com.xlsx"), StandardCopyOption.REPLACE_EXISTING);
            Object[][] otherRows = files.getExcelArray("TiendasGanadoras", ".xlsx", "usuario@example.com", true);
            for (int i = 1; i < otherRows.length; i++) {
                assertEquals(rows[i][1], otherRows[i][1]);
            }
        }
    }

    @Test
    void normalizesNativeDatesInAnyExcelColumnWithoutChangingOrdinaryValues() throws Exception {
        FileClass fileClass = new FileClass();
        FileService files = new FileService(fileClass, root.toString());
        Path directory = Files.createDirectories(root.resolve("Enfoque"));
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("primera");
            header.createCell(1).setCellValue("segunda");
            header.createCell(2).setCellValue("tercera");
            var row = sheet.createRow(1);
            var style = workbook.createCellStyle();
            style.setDataFormat(workbook.createDataFormat().getFormat("m/d/yy"));
            for (int column : new int[]{0, 2}) {
                var cell = row.createCell(column);
                cell.setCellStyle(style);
                cell.setCellValue(LocalDate.of(2026, 10, 26));
            }
            row.createCell(1).setCellValue("texto sin cambios");
            try (var output = Files.newOutputStream(directory.resolve("usuario@example.com.xlsx"))) {
                workbook.write(output);
            }
        }
        Object[][] rows = files.getExcelArray("Enfoque", ".xlsx", "usuario@example.com", true);
        assertEquals("2026-10-26", rows[1][0]);
        assertEquals("texto sin cambios", rows[1][1]);
        assertEquals("2026-10-26", rows[1][2]);
    }

    @Test
    void nativeExcelDatesRemainCompatibleWithEnfoqueValidationAndImport() throws Exception {
        FileClass fileClass = new FileClass();
        FileService files = new FileService(fileClass, root.toString());
        MockMvc filesMvc = MockMvcBuilders.standaloneSetup(new FileController(files, log)).build();
        Path directory = Files.createDirectories(root.resolve("Enfoque"));
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("IDStore");
            header.createCell(1).setCellValue("Date");
            header.createCell(2).setCellValue("Value");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("store");
            var date = row.createCell(1);
            var style = workbook.createCellStyle();
            style.setDataFormat(workbook.createDataFormat().getFormat("m/d/yy"));
            date.setCellStyle(style);
            date.setCellValue(LocalDate.of(2026, 10, 26));
            row.createCell(2).setCellValue("value");
            try (var output = Files.newOutputStream(directory.resolve("usuario@example.com.xlsx"))) {
                workbook.write(output);
            }
        }
        filesMvc.perform(post("/files/validate").session(session).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"FileType":"Enfoque","Extension":".xlsx",
                         "columns":["IDStore","Date","Value"],"types":["String","Date","String"]}
                        """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
        Object[][] rows = files.getExcelArray("Enfoque", ".xlsx", "usuario@example.com", true);
        EnfoqueService enfoque = new EnfoqueService(mock(JdbcTemplate.class), mock(PlatformTransactionManager.class),
                mock(IcmTableService.class), new ObjectMapper(), false);
        assertTrue(enfoque.procesarExcelEnfoque(rows).contains("2026-10-26T00:00:00"));
    }

    @Test
    void rejectsUnformattedNumbersAndInvalidTextInExcelDateColumn() throws Exception {
        FileClass fileClass = new FileClass();
        FileService files = new FileService(fileClass, root.toString());
        MockMvc filesMvc = MockMvcBuilders.standaloneSetup(new FileController(files, log)).build();
        Path directory = Files.createDirectories(root.resolve("BonosTransporte"));
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("Empleado");
            header.createCell(1).setCellValue("Fecha");
            header.createCell(2).setCellValue("CCNom");
            header.createCell(3).setCellValue("Monto");
            header.createCell(4).setCellValue("Motivo");
            var numericRow = sheet.createRow(1);
            numericRow.createCell(0).setCellValue("empleado");
            numericRow.createCell(1).setCellValue(46321);
            var textRow = sheet.createRow(2);
            textRow.createCell(0).setCellValue("empleado");
            textRow.createCell(1).setCellValue("fecha invalida");
            try (var output = Files.newOutputStream(directory.resolve("usuario@example.com.xlsx"))) {
                workbook.write(output);
            }
        }
        filesMvc.perform(post("/files/validate").session(session).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"FileType":"BonosTransporte","Extension":".xlsx",
                         "columns":["Empleado","Fecha","CCNom","Monto","Motivo"],
                         "types":["String","Date","String","Decimal","String"]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.d").value(containsString("no es una fecha válida")));
        Object[][] rows = files.getExcelArray("BonosTransporte", ".xlsx", "usuario@example.com", true);
        assertEquals("46321", rows[1][1]);
        assertEquals("fecha invalida", rows[2][1]);
    }

    @Test
    void insertFailureLogsSafeStageAndSqlStateWithoutExceptionDetails() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenThrow(new SQLException("sensitive exception detail", "23505"));
        FileClass fileClass = new FileClass();
        FileService files = new FileService(fileClass, root.toString());
        MockMvc insertMvc = MockMvcBuilders.standaloneSetup(new BonosTransporteController(
                dataSource, log, mock(PostgreService.class), new SanitizacionClass(log),
                files, mock(QueriesICM.class), fileClass, root.toString())).build();
        Path directory = Files.createDirectories(root.resolve("BonosTransporte"));
        Files.writeString(directory.resolve("usuario@example.com.csv"),
                "Empleado,Fecha,CCNom,Monto,Motivo\n1,2024-01-01,A,1,B\n");

        Logger logger = (Logger) LoggerFactory.getLogger(BonosTransporteController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            insertMvc.perform(post("/bonostransporte/insertData").session(session)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"FileType":"BonosTransporte","Extension":".csv","PersonnelDivision":"division"}
                            """))
                    .andExpect(status().isInternalServerError());
            ILoggingEvent event = appender.list.stream()
                    .filter(entry -> entry.getFormattedMessage().startsWith("Error en insertData."))
                    .findFirst().orElseThrow();
            assertEquals("Error en insertData. Etapa: crear lote; tipo: SQLException; SQLState: 23505.",
                    event.getFormattedMessage());
            assertFalse(event.getFormattedMessage().contains("sensitive exception detail"));
            assertNull(event.getThrowableProxy());
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void rejectsInvalidFilesAndExcessiveSize() throws Exception {
        mvc.perform(multipart("/bonostransporte/uploadfile")
                .file(new MockMultipartFile("file", "bonos.exe", "text/plain", new byte[]{1})).session(session))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/bonostransporte/uploadfile")
                .file(new MockMultipartFile("file", "bonos.xlsx", "application/octet-stream", new byte[0])).session(session))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/bonostransporte/uploadfile")
                .file(new MockMultipartFile("file", "bonos.csv", "text/csv", new byte[0])).session(session))
                .andExpect(status().isBadRequest());
        MultipartFile oversized = mock(MultipartFile.class);
        when(oversized.getOriginalFilename()).thenReturn("bonos.xlsx");
        when(oversized.getSize()).thenReturn(100L * 1024 * 1024 + 1);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        assertEquals(HttpStatus.CONTENT_TOO_LARGE, controller.uploadFile(oversized, request).getStatusCode());
        assertFalse(Files.exists(root.resolve("BonosTransporte")));
    }

    @Test
    void acceptsLimitAndRejectsAnInvalidSessionEmail() throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("bonos.xlsx");
        when(file.getSize()).thenReturn(100L * 1024 * 1024);
        when(file.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[]{1}));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        assertEquals(HttpStatus.OK, controller.uploadFile(file, request).getStatusCode());
        assertTrue(Files.exists(root.resolve("BonosTransporte").resolve("usuario@example.com.xlsx")));
        User invalidUser = new User();
        invalidUser.setEmail("../invalid");
        session.setAttribute("User", invalidUser);
        assertEquals(HttpStatus.UNAUTHORIZED, controller.uploadFile(file, request).getStatusCode());
    }

    @Test
    void sharedFileChecksAndValidationNeverUseAnotherUsersFile() throws Exception {
        Path directory = Files.createDirectories(root.resolve("BonosTransporte"));
        Files.writeString(directory.resolve("otro@example.com.csv"), "A,B\n1,2");
        String check = "{\"FileType\":\"BonosTransporte\",\"Extension\":\".csv\"}";
        String validate = """
                {"FileType":"BonosTransporte","Extension":".csv",
                 "columns":["A","B"],"types":["String","String"]}
                """;
        mvc.perform(post("/files/checkexists").contentType(MediaType.APPLICATION_JSON).content(check))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/files/checkexists").session(session).contentType(MediaType.APPLICATION_JSON).content(check))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(false));
        mvc.perform(post("/files/validate").session(session).contentType(MediaType.APPLICATION_JSON).content(validate))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(containsString("Archivo")));
        Files.writeString(directory.resolve("usuario@example.com.csv"), "A,B\n1,2");
        mvc.perform(post("/files/checkexists").session(session).contentType(MediaType.APPLICATION_JSON).content(check))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
        mvc.perform(post("/files/validate").session(session).contentType(MediaType.APPLICATION_JSON).content(validate))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
        assertTrue(Files.exists(directory.resolve("otro@example.com.csv")));
    }
}
