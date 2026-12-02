package com.icmtools.enfoque.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

import java.nio.file.Path;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.config.IcmToolsProperties;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.services.FileService;
import com.icmtools.backend.security.CsrfTokenValidator;
import com.icmtools.backend.services.MessageService;
import com.icmtools.backend.services.SanitizationService;

import jakarta.servlet.http.Cookie;

class EnfoqueImportSecurityTest {
    @TempDir
    Path root;

    @Test
    void issuesTokenAndAcceptsImportOnlyWithSameSession() throws Exception {
        IcmToolsProperties props = new IcmToolsProperties();
        props.getDevUser().setEmail("user@example.test");
        CsrfTokenValidator csrf = new CsrfTokenValidator();
        EnfoqueService enfoque = mock(EnfoqueService.class);
        Path directory = Files.createDirectory(root.resolve("Enfoque"));
        Files.writeString(directory.resolve("Enfoque.csv"),
                "IDStore,Date,Value\nTienda,28/02/2025,Cliente\n");
        when(enfoque.procesarExcelEnfoque(any(Object[][].class))).thenReturn("[]");
        EnfoqueController controller = new EnfoqueController(props, csrf, new SanitizationService(),
                enfoque, new MessageService(props), mock(Log.class),
                null, null, new FileService(new FileClass(), root.toString()));
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/api/enfoque/csrf").session(session))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")));

        String token = csrf.tokenForSession(session);
        String body = "{\"FileType\":\"Enfoque\",\"Extension\":\".csv\","
                + "\"Society\":\"SOC1\",\"PersonnelDivision\":\"DIV1\"}";
        Cookie cookie = new Cookie(CsrfTokenValidator.COOKIE_NAME, token);
        mvc.perform(post("/api/enfoque/insertar").session(new MockHttpSession()).cookie(cookie)
                        .header(CsrfTokenValidator.HEADER_NAME, token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/enfoque/insertar").session(session).cookie(cookie)
                        .header(CsrfTokenValidator.HEADER_NAME, token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.d").value(0))
                .andExpect(jsonPath("$.registros.enviados").value(0))
                .andExpect(jsonPath("$.registros.insertados").value(0))
                .andExpect(jsonPath("$.registros.invalidos").value(0));
        verify(enfoque).importarCatalogosEnfoque("femcoepdev");
        verify(enfoque).ejecutarValidaciones(eq("user@example.test"), eq("femcoepdev"),
                any(LocalDateTime.class), eq("SOC1"), eq("DIV1"), eq("[]"));

        when(enfoque.registrosInvalidos()).thenReturn(List.of(Map.of("Fila", 2)));
        var resultado = mvc.perform(post("/api/enfoque/insertar").session(session).cookie(cookie)
                        .header(CsrfTokenValidator.HEADER_NAME, token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.registros.invalidos").value(1))
                .andReturn();
        Path reporte = Path.of(new ObjectMapper().readTree(resultado.getResponse().getContentAsByteArray())
                .get("f").asText());
        assertEquals(root, reporte.getParent());
        try (var workbook = WorkbookFactory.create(reporte.toFile())) {
            var sheet = workbook.getSheet("Resultados");
            assertEquals("Fila", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals(2.0, sheet.getRow(1).getCell(0).getNumericCellValue());
        }
    }
}
