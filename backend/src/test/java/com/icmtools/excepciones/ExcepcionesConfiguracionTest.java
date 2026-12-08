package com.icmtools.excepciones;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.excepciones.application.ExcepcionesController;
import com.icmtools.excepciones.dto.ConfiguracionExcepcion;
import com.icmtools.excepciones.services.ExcepcionesService;
import com.icmtools.files.application.services.FileService;

class ExcepcionesConfiguracionTest {
    private static final String RUTA = "/excepciones/configuracion/exceptionconfig";
    private static final String BODY = "{\"Society\":\"S1\",\"PersonnelDivision\":\"D1\"}";
    private ExcepcionesService service;
    private Log log;
    private MockMvc mvc;
    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        service = mock(ExcepcionesService.class);
        log = mock(Log.class);
        ExcepcionesController controller = new ExcepcionesController(service, log,
                new DefaultListableBeanFactory().getBeanProvider(EnvioPGPClass.class),
                mock(FileService.class), mock(FileClass.class), ".");
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
        User user = new User();
        user.setEmail("usuario@example.com");
        user.setModel("DEBUG");
        session = new MockHttpSession();
        session.setAttribute("User", user);
    }

    @Test
    void returnsEscapedTableInRWithBooleanStatusAndDebugModel() throws Exception {
        when(service.listarConfiguracion("usuario@example.com", "femcoepqa", "S1", "D1"))
                .thenReturn(List.of(new ConfiguracionExcepcion("<script>alert(1)</script>", "D&1",
                        "W<1", "J>1", new BigDecimal("1234567890123456789.01"), true, false)));

        mvc.perform(post(RUTA).session(session).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.d").value(true))
                .andExpect(jsonPath("$.r").value(containsString("<table id='Table'")))
                .andExpect(jsonPath("$.r").value(containsString("&lt;script&gt;alert(1)&lt;/script&gt;")))
                .andExpect(jsonPath("$.r").value(not(containsString("<script>"))))
                .andExpect(jsonPath("$.r").value(containsString("D&amp;1")))
                .andExpect(jsonPath("$.r").value(containsString("W&lt;1")))
                .andExpect(jsonPath("$.r").value(containsString("J&gt;1")))
                .andExpect(jsonPath("$.r").value(containsString("$ 1234567890123456789.01")))
                .andExpect(jsonPath("$.r").value(containsString(
                        "<span style='display: none;'>true</span><i class='fas fa-flag text-success'>")))
                .andExpect(jsonPath("$.r").value(containsString(
                        "<span style='display: none;'>false</span><i class='fas fa-flag text-danger'>")));
        verify(service).listarConfiguracion("usuario@example.com", "femcoepqa", "S1", "D1");
        verifyNoMoreInteractions(service);
    }

    @Test
    void returnsFalseWithoutTableWhenEmptyAndUsesSessionModel() throws Exception {
        ((User) session.getAttribute("User")).setModel("modeloSesion");
        when(service.listarConfiguracion("usuario@example.com", "modeloSesion", "S1", "D1"))
                .thenReturn(List.of());
        mvc.perform(post(RUTA).session(session).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.d").value(false))
                .andExpect(jsonPath("$.r").doesNotExist());
        verify(service).listarConfiguracion("usuario@example.com", "modeloSesion", "S1", "D1");
    }

    @Test
    void requiresSession() throws Exception {
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"Society\":\" \",\"PersonnelDivision\":\"D1\"}",
            "{\"Society\":\"S1\",\"PersonnelDivision\":\"\"}",
            "{\"Society\":\"-1\",\"PersonnelDivision\":\"D1\"}",
            "{\"Society\":\"S1\",\"PersonnelDivision\":\"-1\"}"
    })
    void rejectsMissingOrUnselectedFilters(String body) throws Exception {
        mvc.perform(post(RUTA).session(session).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void logsAndNotifiesFailuresWithoutChangingUploadAttempts() throws Exception {
        IllegalStateException failure = new IllegalStateException("Fallo de consulta");
        when(service.listarConfiguracion("usuario@example.com", "femcoepqa", "S1", "D1"))
                .thenThrow(failure);
        mvc.perform(post(RUTA).session(session).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Fallo de consulta"));
        verify(log).insertLog("Excepciones", "listExceptionsConfiguration", "Fallo de consulta");
        verify(log).notificacionError(failure, "Excepciones");
        verify(service).listarConfiguracion("usuario@example.com", "femcoepqa", "S1", "D1");
        verifyNoMoreInteractions(service);
    }
}
