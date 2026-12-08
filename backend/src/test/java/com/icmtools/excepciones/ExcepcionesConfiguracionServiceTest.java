package com.icmtools.excepciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.backend.appcode.Log;
import com.icmtools.excepciones.dto.ConfiguracionExcepcion;
import com.icmtools.excepciones.services.ExcepcionesService;
import com.icmtools.integrations.application.services.IcmTableService;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import com.icmtools.shared.plantillacorreo.application.services.CorreoAttachmentFactory;

class ExcepcionesConfiguracionServiceTest {
    private JdbcTemplate jdbc;
    private IcmTableService icm;
    private ExcepcionesService service;

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        icm = mock(IcmTableService.class);
        service = new ExcepcionesService(jdbc, mock(TransactionTemplate.class), new ObjectMapper(),
                mock(RestIcmClient.class), mock(CorreoAttachmentFactory.class), mock(Log.class), icm);
    }

    @Test
    void sendsSixIndependentCatalogJsonParametersInLegacyOrderAndMapsResult() throws Exception {
        String[] tablas = {"CatSociety", "CatPersonalDivision", "CatWageType", "CatJobKey", "CatPlaza", "CatDistrict"};
        String[] ids = {"IDSociety", "IDPersonalDivision", "IDWageType", "IDJobKey", "IDPlaza", "IDDistrict"};
        String[] json = new String[tablas.length];
        for (int i = 0; i < tablas.length; i++) {
            json[i] = "[{\"" + ids[i] + "\":\"01\",\"Description\":\"Descripcion\"}]";
            when(icm.getTableAsJson(tablas[i], List.of(ids[i], "Description"), "modelo")).thenReturn(json[i]);
        }
        ResultSet result = mock(ResultSet.class);
        when(result.getString("plaza")).thenReturn("P1");
        when(result.getString("district")).thenReturn("D1");
        when(result.getString("IDWageType")).thenReturn("W1");
        when(result.getString("IDJobKey")).thenReturn("J1");
        when(result.getBigDecimal("MaximumValue")).thenReturn(new BigDecimal("1000.25"));
        when(result.getBoolean("Allowsnegative")).thenReturn(true);
        when(result.getBoolean("IsActive")).thenReturn(false);
        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<ConfiguracionExcepcion>>any(), any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<ConfiguracionExcepcion> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(result, 0));
                });

        assertEquals(List.of(new ConfiguracionExcepcion("P1", "D1", "W1", "J1",
                        new BigDecimal("1000.25"), true, false)),
                service.listarConfiguracion("usuario", "modelo", "S1", "DP1"));
        verify(jdbc).query(
                ArgumentMatchers.eq("SELECT * FROM public.spicmtoolsexceptionsconfigurationselect("
                        + "?, ?, ?, ?, ?::json, ?::json, ?::json, ?::json, ?::json, ?::json)"),
                ArgumentMatchers.<RowMapper<ConfiguracionExcepcion>>any(),
                ArgumentMatchers.eq("modelo"), ArgumentMatchers.eq("usuario"),
                ArgumentMatchers.eq("S1"), ArgumentMatchers.eq("DP1"),
                ArgumentMatchers.eq(json[0]), ArgumentMatchers.eq(json[1]), ArgumentMatchers.eq(json[2]),
                ArgumentMatchers.eq(json[3]), ArgumentMatchers.eq(json[4]), ArgumentMatchers.eq(json[5]));
    }

    @Test
    void propagatesCatalogFailureWithoutCallingDatabase() {
        IllegalStateException failure = new IllegalStateException("ICM no disponible");
        when(icm.getTableAsJson("CatSociety", List.of("IDSociety", "Description"), "modelo")).thenThrow(failure);
        assertEquals(failure, assertThrows(IllegalStateException.class,
                () -> service.listarConfiguracion("usuario", "modelo", "S1", "DP1")));
        verifyNoInteractions(jdbc);
    }
}
