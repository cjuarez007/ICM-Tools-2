package com.icmtools.files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import com.icmtools.backend.appcode.User;
import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.enfoque.application.service.EnfoqueController;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.services.FileService;
import com.icmtools.files.controllers.FileController;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import static org.mockito.Mockito.mock;

class FileUploadedDeletionTest {
    @TempDir
    Path root;
    private FileService service;
    private FileController controller;
    private MockHttpServletRequest httpRequest;

    @BeforeEach
    void setUp() {
        service = new FileService(new FileClass(), root.toString());
        controller = new FileController(service, mock(Log.class));
        httpRequest = new MockHttpServletRequest();
    }

    @Test
    void deletesOnlySessionUsersFileInRequestedModule() throws Exception {
        Path target = createFile("TiendasGanadoras", "usuario@example.com.xlsx");
        Path otherModule = createFile("OtroModulo", "usuario@example.com.xlsx");
        Path otherUser = createFile("TiendasGanadoras", "otro@example.com.xlsx");
        Path otherExtension = createFile("TiendasGanadoras", "usuario@example.com.csv");
        User user = new User();
        user.setEmail("usuario@example.com");
        httpRequest.getSession().setAttribute("User", user);

        assertEquals(true, controller.deleteUploaded(
                new CheckFileRequest("TiendasGanadoras", ".xlsx"), httpRequest).get("d"));
        assertFalse(Files.exists(target));
        assertTrue(Files.exists(otherModule));
        assertTrue(Files.exists(otherUser));
        assertTrue(Files.exists(otherExtension));
    }

    @Test
    void rejectsRequestsWithoutSessionOrEmail() {
        CheckFileRequest request = new CheckFileRequest("TiendasGanadoras", ".xlsx");
        ResponseStatusException missingSession = assertThrows(ResponseStatusException.class,
                () -> controller.deleteUploaded(request, httpRequest));
        assertEquals(HttpStatus.UNAUTHORIZED, missingSession.getStatusCode());
        httpRequest.getSession().setAttribute("User", new User());
        ResponseStatusException missingEmail = assertThrows(ResponseStatusException.class,
                () -> controller.deleteUploaded(request, httpRequest));
        assertEquals(HttpStatus.UNAUTHORIZED, missingEmail.getStatusCode());
    }

    @Test
    void endpointAcceptsFrontendRequestAndRequiresSession() throws Exception {
        Path target = createFile("TiendasGanadoras", "usuario@example.com.xlsx");
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();
        String body = "{\"FileType\":\"TiendasGanadoras\",\"Extension\":\".xlsx\"}";
        mvc.perform(delete("/files/deleteuploaded").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        assertTrue(Files.exists(target));

        User user = new User();
        user.setEmail("usuario@example.com");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("User", user);
        mvc.perform(delete("/files/deleteuploaded").session(session)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
        assertFalse(Files.exists(target));
    }

    @Test
    void checksTiendasUploadForSessionUserOnly() throws Exception {
        createFile("TiendasGanadoras", "otro@example.com.csv");
        createFile("TiendasGanadoras", "TiendasGanadoras.csv");
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();
        User user = new User();
        user.setEmail("usuario@example.com");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("User", user);
        var check = post("/files/checkexists").session(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"FileType\":\"TiendasGanadoras\",\"Extension\":\".csv\"}");
        mvc.perform(check).andExpect(status().isOk()).andExpect(jsonPath("$.d").value(false));
        Files.writeString(root.resolve("TiendasGanadoras").resolve("usuario@example.com.csv"), "ID,Value");
        mvc.perform(check).andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
    }

    @Test
    void enfoqueUploadsAndReadsOnlyTheCurrentUsersFile() throws Exception {
        var enfoque = new EnfoqueController("", null, null, null, null, service, null, new FileClass(), root.toString());
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller, enfoque).build();
        var file = new org.springframework.mock.web.MockMultipartFile("file", "datos.csv",
                "text/csv", "IDStore,Date,Value".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var upload = org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .multipart("/enfoque/uploadfile").file(file);
        mvc.perform(upload).andExpect(status().isUnauthorized());
        User user = new User();
        user.setEmail("usuario@example.com");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("User", user);
        mvc.perform(upload.session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.d").value(true));
        assertTrue(Files.isRegularFile(root.resolve("Enfoque").resolve("usuario@example.com.csv")));
        var check = post("/files/checkexists").contentType(MediaType.APPLICATION_JSON)
                .content("{\"FileType\":\"Enfoque\",\"Extension\":\".csv\"}");
        mvc.perform(check.session(session)).andExpect(jsonPath("$.d").value(true));
        user.setEmail("otro@example.com");
        mvc.perform(check.session(session)).andExpect(jsonPath("$.d").value(false));
    }

    @Test
    void rejectsInvalidInputsAndDoesNotDeleteOtherFiles() throws Exception {
        Path existing = createFile("TiendasGanadoras", "usuario@example.com.xlsx");
        assertEquals(false, service.deleteUploaded(new CheckFileRequest("../TiendasGanadoras", ".xlsx"),
                "usuario@example.com").get("d"));
        assertEquals(false, service.deleteUploaded(new CheckFileRequest("TiendasGanadoras", ".exe"),
                "usuario@example.com").get("d"));
        assertEquals(false, service.deleteUploaded(new CheckFileRequest("TiendasGanadoras", ".xlsx"),
                "../usuario@example.com").get("d"));
        assertEquals(false, service.deleteUploaded(new CheckFileRequest("TiendasGanadoras", ".csv"),
                "usuario@example.com").get("d"));
        assertTrue(Files.exists(existing));
    }

    @ParameterizedTest
    @CsvSource({"Enfoque,15/01/2026,false", "TiendasGanadoras,2026-01-15,true"})
    void appliesDateRulesByModule(String module, String expectedExcelDate, boolean acceptsInvalidDay) throws Exception {
        String email = "usuario@example.com";
        Path xlsx = createFile(module, email + ".xlsx");
        try (var workbook = new XSSFWorkbook(); var output = Files.newOutputStream(xlsx)) {
            var cell = workbook.createSheet().createRow(0).createCell(0);
            var style = workbook.createCellStyle();
            style.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd"));
            cell.setCellStyle(style);
            cell.setCellValue(LocalDate.of(2026, 1, 15));
            workbook.write(output);
        }
        assertEquals(expectedExcelDate, service.getExcelArray(module, ".xlsx", email, true)[0][0]);

        Files.writeString(xlsx.resolveSibling(email + ".csv"), "IDStore,Date,Value\n1,31/02/2026,A");
        User user = new User();
        user.setEmail(email);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("User", user);
        var result = MockMvcBuilders.standaloneSetup(controller).build().perform(
                post("/files/validate").session(session).contentType(MediaType.APPLICATION_JSON).content("""
                {"FileType":"%s","Extension":".csv","columns":["IDStore","Date","Value"],"types":["String","Date","String"]}
                """.formatted(module))).andExpect(status().isOk());
        if (acceptsInvalidDay) {
            result.andExpect(jsonPath("$.d").value(true));
        } else {
            result.andExpect(jsonPath("$.d").value(org.hamcrest.Matchers.containsString("no es una fecha válida")));
        }
    }

    private Path createFile(String module, String name) throws Exception {
        Path directory = Files.createDirectories(root.resolve(module));
        return Files.writeString(directory.resolve(name), "contenido");
    }
}
