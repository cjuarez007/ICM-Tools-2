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
import java.util.Map;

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
    private static final String RUTA_HISTORIAL = "/excepciones/selectexceptionshistory";
    private static final String BODY = "{\"Society\":\"S1\",\"PersonnelDivision\":\"D1\"}";
    private static final String HISTORIAL_BODY = "{\"Period\":\"P1\",\"Society\":\"S1\",\"PersonnelDivision\":\"D1\"}";
    private static final String RUTA_DETALLE_HISTORIAL = "/excepciones/selectexceptionshistorydetails";
    private static final String DETALLE_HISTORIAL_BODY = "{\"LotData\":\"7\"}";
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
    void requiresSession() throws Exception {
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void historyReturnsEscapedTableWithStatusIcon() throws Exception {
        when(service.historialCargas("usuario@example.com", "femcoepqa", "P1", "S1", "D1"))
                .thenReturn(List.of(Map.of("lot", 7L, "uploaddate", "2026-12-08T09:56:11",
                        "usuario", "<b>usuario</b>", "period", "P1", "status", "IMPORTADO",
                        "fecha", "2026-12-08")));
        mvc.perform(post(RUTA_HISTORIAL).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content(HISTORIAL_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.d").value(containsString("<table id='Table'")))
                .andExpect(jsonPath("$.d").value(containsString("<td>7</td>")))
                .andExpect(jsonPath("$.d").value(containsString("&lt;b&gt;usuario&lt;/b&gt;")))
                .andExpect(jsonPath("$.d").value(containsString("fa-upload fa-fw")))
                .andExpect(jsonPath("$.d").value(containsString("btn-ver-detalle")));
        verify(service).historialCargas("usuario@example.com", "femcoepqa", "P1", "S1", "D1");
    }

    @Test
    void historyReturnsFalseWhenEmpty() throws Exception {
        when(service.historialCargas("usuario@example.com", "femcoepqa", "P1", "S1", "D1"))
                .thenReturn(List.of());
        mvc.perform(post(RUTA_HISTORIAL).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content(HISTORIAL_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.d").value(false));
    }

    @Test
    void historyDetailsReturnsEscapedTable() throws Exception {
        when(service.detalleHistorial("usuario@example.com", "femcoepqa", 7L))
                .thenReturn(List.of(Map.of("payee", "<b>E1</b>",
                        "fecha", java.time.LocalDateTime.of(2026, 12, 8, 0, 0),
                        "idwagetype", "CC1", "amount", "150.5", "reason", "Motivo & detalle")));
        mvc.perform(post(RUTA_DETALLE_HISTORIAL).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content(DETALLE_HISTORIAL_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.d").value(containsString("<table id='DetailsTable'")))
                .andExpect(jsonPath("$.d").value(containsString("&lt;b&gt;E1&lt;/b&gt;")))
                .andExpect(jsonPath("$.d").value(containsString("<td>08/12/2026 00:00:00</td>")))
                .andExpect(jsonPath("$.d").value(containsString("Motivo &amp; detalle")));
        verify(service).detalleHistorial("usuario@example.com", "femcoepqa", 7L);
    }

    @Test
    void historyDetailsReturnsFalseWhenEmpty() throws Exception {
        when(service.detalleHistorial("usuario@example.com", "femcoepqa", 7L)).thenReturn(List.of());
        mvc.perform(post(RUTA_DETALLE_HISTORIAL).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content(DETALLE_HISTORIAL_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.d").value(false));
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
