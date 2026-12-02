package com.icmtools.shared;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.icmtools.backend.appcode.User;
import com.icmtools.shared.controllers.SharedController;
import com.icmtools.integrations.infrastructure.config.IcmProperties;
import com.icmtools.shared.periods.application.dto.PeriodDto;
import com.icmtools.shared.periods.application.services.PeriodService;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import com.icmtools.shared.sociedades.application.services.SociedadService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SharedSocietiesControllerTest {
    private final SociedadService societies = Mockito.mock(SociedadService.class);
    private final PersonalDivisionService divisions = Mockito.mock(PersonalDivisionService.class);
    private final PeriodService periods = Mockito.mock(PeriodService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new SharedController(societies, divisions,
                    new IcmProperties(null, null, null, null, "default-model"),
                    periods, "dev@example.com", "femcoepdev")).build();

    @Test
    void preservesBothDivisionResponseFormatsWithOneCatalog() throws Exception {
        when(divisions.getPersonnelDExternalTables("dev@example.com", "default-model", "10"))
                .thenReturn(List.of(new PersonalDivisionDto("12", "(12) Norte")));
        mvc.perform(get("/api/shared/personneldivisions").param("Society", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.l[0].PersonnelDivisionValue").value("12"))
                .andExpect(jsonPath("$.l[0].PersonnelDivisionName").value("(12) Norte"));
        mvc.perform(get("/shared/personneldivisions").param("society", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].personalDivision").value("12"))
                .andExpect(jsonPath("$[0].description").value("(12) Norte"));
    }

    @Test
    void loadsSocietiesUsingSessionAndSerializesCatalog() throws Exception {
        User user = new User();
        user.setEmail("Usuario@example.com");
        user.setModel("DEBUG");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("User", user);
        when(societies.getSocietiesExternalTables("usuario@example.com", "femcoepdev"))
                .thenReturn(List.of(new SociedadDto("10", "(10) Sociedad")));

        mvc.perform(get("/api/shared/societies").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].IDSociety").value("10"))
                .andExpect(jsonPath("$[0].Description").value("(10) Sociedad"));
        verify(societies).getSocietiesExternalTables("usuario@example.com", "femcoepdev");
    }

    @Test
    void requiresSessionIfNoParametersAreProvided() throws Exception {
        mvc.perform(get("/api/shared/societies")).andExpect(status().isUnauthorized());
        mvc.perform(get("/shared/societies")).andExpect(status().isOk());
        verify(societies).getSocietiesExternalTables("dev@example.com", "default-model");
    }

    @Test
    void preservesExistingExplicitParameters() throws Exception {
        when(societies.getSocietiesExternalTables("usuario@example.com", "modelo"))
                .thenReturn(List.of());
        mvc.perform(get("/shared/societies")
                .param("email", "Usuario@example.com").param("model", "Modelo"))
                .andExpect(status().isOk());
        verify(societies).getSocietiesExternalTables("usuario@example.com", "modelo");
    }

    @Test
    void loadsPeriodsFromFrontendRouteWithDefaultLimit() throws Exception {
        when(periods.getPeriods(2, "modelo")).thenReturn(List.of(new PeriodDto("01", "Periodo")));
        mvc.perform(get("/api/shared/periods").param("model", "Modelo"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].periodId").value("01"));
    }
}
