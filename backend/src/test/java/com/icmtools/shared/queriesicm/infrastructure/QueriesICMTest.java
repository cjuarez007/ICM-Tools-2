package com.icmtools.shared.queriesicm.infrastructure;

import com.icmtools.integrations.application.dto.IcmColumnDefinitionDto;
import com.icmtools.integrations.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.application.dto.IcmQueryResponseDto;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class QueriesICMTest {
    private static final String SQL = "SELECT * FROM \"GetICMToolsQueryICM\"(?)";
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final RestIcmClient client = mock(RestIcmClient.class);
    private final QueriesICM queries = new QueriesICM(jdbc, client);
    private final IcmQueryResponseDto response = new IcmQueryResponseDto(
            List.of(new IcmColumnDefinitionDto("valor", "string", true)),
            List.of(List.of("resultado")));

    @BeforeEach
    void setUp() {
        when(client.query(any(), anyString())).thenReturn(response);
    }

    private void template(String sql) {
        when(jdbc.query(eq(SQL), ArgumentMatchers.<RowMapper<String>>any(), eq(6))).thenReturn(List.of(sql));
    }

    @Test
    void retrievesAndExecutesQueryWithEscapedValues() {
        template("SELECT \"Name_\" FROM \"Time_\" WHERE \"Name_\" = '@periodo' OR \"Name_\" = '@periodo'");
        String query = "SELECT \"Name_\" FROM \"Time_\" WHERE \"Name_\" = 'a'' OR 1=1 --' OR \"Name_\" = 'a'' OR 1=1 --'";
        assertSame(response, queries.getQuery(6, "modelo", Map.of("@periodo", "a' OR 1=1 --")));
        verify(client).query(new IcmQueryRequestDto(query, 0, 0), "modelo");
    }

    @Test
    void executesQueryWithoutParametersAndPreservesQuotesAndNewlines() {
        String query = "SELECT \"Name_\"\nFROM \"Time_\" WHERE \"Name_\" = 'O''Brien'";
        template(query);
        assertSame(response, queries.getQuery(6, "modelo"));
        verify(client).query(new IcmQueryRequestDto(query, 0, 0), "modelo");
    }

    @Test
    void rejectsMissingParameters() {
        template("SELECT '@periodo'");
        assertThrows(IllegalArgumentException.class, () -> queries.getQuery(6, "modelo"));
        verifyNoInteractions(client);
    }

    @Test
    void ignoresExtraParametersWhileSubstitutingThosePresent() {
        template("SELECT '@periodo'");
        assertSame(response, queries.getQuery(6, "modelo", Map.of("@periodo", "ok", "@Usuario", "user@example.test")));
        verify(client).query(new IcmQueryRequestDto("SELECT 'ok'", 0, 0), "modelo");
    }

    @Test
    void ignoresParametersWhenTemplateHasNoMarkers() {
        template("SELECT 1");
        assertSame(response, queries.getQuery(6, "modelo", Map.of("@Usuario", "user@example.test")));
        verify(client).query(new IcmQueryRequestDto("SELECT 1", 0, 0), "modelo");
    }

    @Test
    void rejectsUnsafeMarkerPositionsAndUnsupportedSqlSyntax() {
        for (String query : List.of(
                "SELECT @periodo", "SELECT 'prefix @periodo'", "SELECT E'@periodo'",
                "SELECT \"@periodo\"", "SELECT 1 -- '@periodo'",
                "SELECT /* '@periodo' */ 1", "SELECT $$'@periodo'$$",
                "SELECT 'unterminated")) {
            template(query);
            assertThrows(IllegalArgumentException.class,
                    () -> queries.getQuery(6, "modelo", Map.of("@periodo", "value")), query);
        }
        verifyNoInteractions(client);
    }

    @Test
    void rejectsBackslashesControlCharactersAndInvalidNames() {
        template("SELECT '@periodo'");
        for (String value : List.of("\\'", "line\nbreak", "\u0000", "x".repeat(1025))) {
            assertThrows(IllegalArgumentException.class,
                    () -> queries.getQuery(6, "modelo", Map.of("@periodo", value)));
        }
        assertThrows(IllegalArgumentException.class,
                () -> queries.getQuery(6, "modelo", Map.of("periodo", "x")));
        verifyNoInteractions(client);
    }

    @Test
    void handlesMissingQueryAndInvalidResponseExplicitly() {
        when(jdbc.query(eq(SQL), ArgumentMatchers.<RowMapper<String>>any(), eq(6))).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> queries.getQuery(6, "modelo"));
        verifyNoInteractions(client);

        template("SELECT 1");
        when(client.query(any(), anyString())).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> queries.getQuery(6, "modelo"));
    }
}
