package com.icmtools.bonostransporte.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

import javax.sql.DataSource;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.backend.customservice.PostgreService;
import com.icmtools.files.application.services.FileService;
import com.icmtools.files.controllers.FileController;
import com.icmtools.shared.queriesicm.infrastructure.QueriesICM;
import com.icmtools.shared.sanitización.SanitizacionClass;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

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
    void rejectsInvalidFilesAndExcessiveSize() throws Exception {
        mvc.perform(multipart("/bonostransporte/uploadfile")
                .file(new MockMultipartFile("file", "bonos.exe", "text/plain", new byte[]{1})).session(session))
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
