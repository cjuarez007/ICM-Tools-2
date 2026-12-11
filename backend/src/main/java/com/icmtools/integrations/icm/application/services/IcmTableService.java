
package com.icmtools.integrations.icm.application.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.integrations.icm.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.icm.infrastructure.clients.RestIcmClient;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class IcmTableService {

    private final RestIcmClient icmClient;
    private final ObjectMapper objectMapper;

    public IcmTableService(
            RestIcmClient icmClient,
            ObjectMapper objectMapper) {

        this.icmClient = icmClient;
        this.objectMapper = objectMapper;
    }
    /**
     * Consulta una tabla de ICM y convierte sus resultados a formato JSON.
     *
     * <p>Construye dinámicamente una consulta SQL utilizando el nombre de la tabla
     * y las columnas indicadas. Valida los identificadores para evitar la
     * incorporación de nombres inválidos en la consulta.</p>
     *
     * @param tableName nombre de la tabla que se consultará.
     * @param columns columnas que se incluirán en la consulta.
     * @param model modelo de ICM sobre el que se ejecutará la consulta.
     * @return resultados de la consulta serializados en formato JSON.
     */
    public String getTableAsJson(
            String tableName,
            List<String> columns,
            String model) {

        if (tableName == null ||
                !tableName.matches("[A-Za-z_][A-Za-z0-9_]*") ||
                columns == null ||
                columns.isEmpty()) {

            throw new IllegalArgumentException(
                    "Nombre de tabla o columnas inválidos."
            );
        }

        for (String column : columns) {
            if (column == null ||
                    !column.matches("[A-Za-z_][A-Za-z0-9_]*")) {

                throw new IllegalArgumentException(
                        "Nombre de columna inválido: " + column
                );
            }
        }

        String selectedColumns = columns.stream()
                .map(column -> "\"" + column + "\"")
                .collect(Collectors.joining(", "));

        var request = new IcmQueryRequestDto(
                """
                SELECT %s
                FROM "%s"
                """.formatted(selectedColumns, tableName),
                0,
                0
        );

        var response = icmClient.query(request, model);

        var rows = new ArrayList<Map<String, Object>>();

        for (var row : response.data()) {

            var item = new LinkedHashMap<String, Object>();

            for (int i = 0; i < response.columnDefinitions().size(); i++) {

                String columnName = response.columnDefinitions()
                        .get(i).name();

                Object value = i < row.size() ? row.get(i) : null;

                item.put(columnName, value);
            }

            rows.add(item);
        }

        try {
            return objectMapper.writeValueAsString(rows);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(
                    "Error al serializar resultado de ICM.", e
            );
        }
    }
}
