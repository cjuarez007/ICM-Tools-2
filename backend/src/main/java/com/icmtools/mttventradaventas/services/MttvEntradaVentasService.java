package com.icmtools.mttventradaventas.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.integrations.application.services.IcmTableService;
import com.icmtools.mttventradaventas.dto.Registro;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Logica de MTTV Entrada Ventas migrada del controlador VB.NET. */
@Service
public class MttvEntradaVentasService {

    private final DataSource dataSource;
    private final IcmTableService icmTableService;
    private final ObjectMapper objectMapper;

    public MttvEntradaVentasService(DataSource dataSource,
                                    IcmTableService icmTableService,
                                    ObjectMapper objectMapper) {
        this.dataSource = dataSource;
        this.icmTableService = icmTableService;
        this.objectMapper = objectMapper;
    }

    public String catalogosAsJson(String table, List<String> columns, String model) {
        return icmTableService.getTableAsJson(table, columns, model);
    }

    public String registrosAsJson(List<Registro> registros) {
        try {
            return objectMapper.writeValueAsString(registros);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("No se pudo serializar la informacion del Excel.", error);
        }
    }

    /** Ejecuta public.z_mt_inc_variable_entrada_vtas y devuelve todas las filas de resultado. */
    public List<Map<String, Object>> ejecutarProceso(String registrosJson,
                                                      String catStoreJson,
                                                      String catPlazaJson) throws SQLException {
        String sql = "SELECT * FROM public.z_mt_inc_variable_entrada_vtas(CAST(? AS json), CAST(? AS json), CAST(? AS json))";
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setQueryTimeout(60 * 30);
            statement.setString(1, registrosJson);
            statement.setString(2, catStoreJson);
            statement.setString(3, catPlazaJson);
            try (ResultSet result = statement.executeQuery()) {
                ResultSetMetaData metadata = result.getMetaData();
                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int column = 1; column <= metadata.getColumnCount(); column++) {
                        row.put(metadata.getColumnLabel(column), result.getObject(column));
                    }
                    rows.add(row);
                }
            }
        }
        return rows;
    }
}
