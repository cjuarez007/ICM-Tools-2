package com.icmtools.shared.controllers;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import com.icmtools.shared.periods.application.dto.PeriodDto;
import com.icmtools.shared.periods.application.services.PeriodService;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.sociedades.application.services.SociedadService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SharedPeriodsSessionTest {
    private final PeriodService periods = mock(PeriodService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SharedController(
            mock(SociedadService.class), mock(PersonalDivisionService.class), periods)).build();

    @Test
    void obtainsTheModelFromTheRequestAndUsesDefaultLimit() throws Exception {
        when(periods.getPeriods(2, "femcoepqa")).thenReturn(List.of(new PeriodDto("P1", "Periodo 1")));
        mvc.perform(get("/shared/periods").param("model", "FEMCOEPQA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].periodId").value("P1"))
                .andExpect(jsonPath("$[0].periodName").value("Periodo 1"));
    }

    @Test
    void resolvesDebugAndReturnsNoContent() throws Exception {
        when(periods.getPeriods(2, "femcoepqa")).thenReturn(List.of());
        mvc.perform(get("/shared/periods").param("model", "DEBUG")).andExpect(status().isNoContent());
        verify(periods).getPeriods(2, "femcoepqa");
    }

    @Test
    void requiresANonBlankModel() throws Exception {
        mvc.perform(get("/shared/periods")).andExpect(status().isBadRequest());
        mvc.perform(get("/shared/periods").param("model", " ")).andExpect(status().isBadRequest());
        verifyNoInteractions(periods);
    }

    @Test
    void usesRequestedModelAndLimit() throws Exception {
        when(periods.getPeriods(1, "production")).thenReturn(List.of());
        mvc.perform(get("/shared/periods").param("model", "PRODUCTION").param("limit", "1"))
                .andExpect(status().isNoContent());
        verify(periods).getPeriods(1, "production");
        verifyNoMoreInteractions(periods);
    }
}
