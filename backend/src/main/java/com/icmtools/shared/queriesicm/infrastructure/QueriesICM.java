package com.icmtools.shared.queriesicm.infrastructure;

import com.icmtools.integrations.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.application.dto.IcmQueryResponseDto;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class QueriesICM {

    private static final Pattern PARAMETER = Pattern.compile("@[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern DOLLAR_QUOTE = Pattern.compile("\\$(?:[A-Za-z_][A-Za-z0-9_]*)?\\$");
    private static final int MAX_PARAMETER_LENGTH = 1024;
    private final JdbcTemplate jdbcTemplate;
    private final RestIcmClient icmClient;

    public QueriesICM(JdbcTemplate jdbcTemplate, RestIcmClient icmClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.icmClient = icmClient;
    }

    public IcmQueryResponseDto getQuery(int id, String modelo) {
        return getQuery(id, modelo, Map.of());
    }

    /**
     * Ejecuta una consulta guardada en PostgreSQL contra el modelo de ICM.
     * Los marcadores deben ocupar un literal de texto completo, por ejemplo '@periodo'.
     */
    public IcmQueryResponseDto getQuery(int id, String modelo, Map<String, String> parametros) {
        if (modelo == null || modelo.isBlank()) {
            throw new IllegalArgumentException("El modelo de ICM es obligatorio.");
        }
        Map<String, String> values = parametros == null ? Map.of() : parametros;
        for (var entry : values.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (key == null || !PARAMETER.matcher(key).matches() || value == null
                    || value.length() > MAX_PARAMETER_LENGTH || value.indexOf('\\') >= 0
                    || value.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Parametro de consulta ICM invalido.");
            }
        }

        List<String> queries = jdbcTemplate.query(
                "SELECT * FROM \"GetICMToolsQueryICM\"(?)",
                (rs, rowNum) -> rs.getString("Consulta"),
                id);
        if (queries.isEmpty() || queries.get(0) == null || queries.get(0).isBlank()) {
            throw new IllegalStateException("Query ICM no encontrado o sin consulta.");
        }

        String query = substituteParameters(queries.get(0), values);
        IcmQueryResponseDto response = icmClient.query(new IcmQueryRequestDto(query, 0, 0), modelo);
        if (response == null || response.columnDefinitions() == null || response.data() == null) {
            throw new IllegalStateException("La respuesta de ICM no contiene los resultados esperados.");
        }
        return response;
    }

    private static String substituteParameters(String template, Map<String, String> values) {
        StringBuilder result = new StringBuilder(template.length());
        for (int i = 0; i < template.length();) {
            char current = template.charAt(i);
            if (current == '\'' || current == '"') {
                int start = i++;
                boolean closed = false;
                while (i < template.length()) {
                    char c = template.charAt(i++);
                    if (c == '\\') {
                        throw new IllegalArgumentException("La plantilla contiene escapes SQL no admitidos.");
                    }
                    if (c == current) {
                        if (i < template.length() && template.charAt(i) == current) {
                            i++;
                        } else {
                            closed = true;
                            break;
                        }
                    }
                }
                if (!closed) {
                    throw new IllegalArgumentException("La plantilla contiene un literal sin cerrar.");
                }
                String token = template.substring(start, i);
                String content = token.substring(1, token.length() - 1);
                if (current == '\'' && PARAMETER.matcher(content).matches()
                        && (start == 0 || !isSqlIdentifierChar(template.charAt(start - 1)))) {
                    if (!values.containsKey(content)) {
                        throw new IllegalArgumentException("Falta un parametro de la consulta ICM.");
                    }
                    result.append('\'').append(values.get(content).replace("'", "''")).append('\'');
                } else {
                    if (PARAMETER.matcher(content).find()) {
                        throw new IllegalArgumentException("Marcador de consulta en una posicion no admitida.");
                    }
                    result.append(token);
                }
            } else {
                if ((current == '-' && i + 1 < template.length() && template.charAt(i + 1) == '-')
                        || (current == '/' && i + 1 < template.length() && template.charAt(i + 1) == '*')
                        || (current == '$' && DOLLAR_QUOTE.matcher(template.substring(i)).lookingAt())
                        || (current == '@' && PARAMETER.matcher(template.substring(i)).lookingAt())) {
                    throw new IllegalArgumentException("La plantilla contiene sintaxis o marcadores no admitidos.");
                }
                result.append(current);
                i++;
            }
        }
        return result.toString();
    }

    private static boolean isSqlIdentifierChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }
}
