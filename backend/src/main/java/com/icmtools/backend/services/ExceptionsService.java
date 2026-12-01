package com.icmtools.backend.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.backend.config.PostgresConnectionFactory;

/**
 * Logica de Enfoque: importa los catalogos del modelo ICM (BulkInserts del
 * legado), convierte el Excel a JSON y ejecuta las funciones de PostgreSQL
 * Enfoque_Validaciones, Enfoque_RegistrosInvalidos y Enfoque_InformacionCorreo
 * (mismas que el controller legado).
 */
@Service
public class ExceptionsService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EnfoqueService.class);

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT));

    private static final DateTimeFormatter JSON_DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss");

    private final JdbcTemplate pgsql;
    private final JdbcTemplate icm;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ExceptionsService(PostgresConnectionFactory connectionFactory,
                          @Nullable @Qualifier("icmJdbcTemplate") JdbcTemplate icm) {
        this.pgsql = new JdbcTemplate(connectionFactory.createDataSource());
        this.icm = icm;
    }

    /**
     * Copia los catalogos del modelo ICM hacia PostgreSQL (BulkInserts del
     * legado): CatEnfoqueTipos -> Enfoque_CatEnfoqueTipos y
     * CfgStoreHierarchy -> Enfoque_CfgStoreHierarchy.
     */
    public void importarCatalogosEnfoque(String modelo) {
        if (icm == null) {
            LOGGER.warn("Base ICM no configurada (icmtools.icm.url); se omite la importacion de catalogos.");
            return;
        }

        List<Map<String, Object>> tipos = icm.queryForList(
                "SELECT Codigo, Descripcion FROM " + modelo + ".CatEnfoqueTipos");
        pgsql.update("TRUNCATE TABLE public.\"Enfoque_CatEnfoqueTipos\"");
        pgsql.batchUpdate(
                "INSERT INTO public.\"Enfoque_CatEnfoqueTipos\" (\"Codigo\", \"Descripcion\") VALUES (?, ?)",
                tipos.stream()
                        .map(row -> new Object[] { row.get("Codigo"), row.get("Descripcion") })
                        .toList());

        List<Map<String, Object>> tiendas = icm.queryForList(
                "SELECT IDStore, IDSociety, IDPersonalDivision FROM " + modelo + ".CfgStoreHierarchy");
        pgsql.update("TRUNCATE TABLE public.\"Enfoque_CfgStoreHierarchy\"");
        pgsql.batchUpdate(
                "INSERT INTO public.\"Enfoque_CfgStoreHierarchy\" (\"IDStore\", \"IDSociety\", \"IDPersonalDivision\") VALUES (?, ?, ?)",
                tiendas.stream()
                        .map(row -> new Object[] { row.get("IDStore"), row.get("IDSociety"), row.get("IDPersonalDivision") })
                        .toList());
    }

    /** Registro de Enfoque serializado con los mismos nombres que el legado. */
    public record RegistroEnfoque(
            @JsonProperty("IDStore") String idStore,
            @JsonProperty("Date") String date,
            @JsonProperty("Value") String value) {
    }

    /**
     * Convierte las filas del Excel (encabezado en la fila 0, datos desde la 1)
     * al JSON esperado por Enfoque_Validaciones.
     */
    public String procesarExcelEnfoque(Object[][] excelArray) {
        List<RegistroEnfoque> registros = new ArrayList<>();
        for (int row = 1; row < excelArray.length; row++) {
            Object[] cells = excelArray[row];
            if (cells == null || isEmptyRow(cells)) {
                continue;
            }
            String idStore = asText(cells.length > 0 ? cells[0] : null);
            LocalDate date = parseDate(cells.length > 1 ? cells[1] : null);
            String value = asText(cells.length > 2 ? cells[2] : null);
            registros.add(new RegistroEnfoque(idStore, date.atStartOfDay().format(JSON_DATE), value));
        }
        try {
            return objectMapper.writeValueAsString(registros);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("No se pudo serializar la informacion del Excel.", ex);
        }
    }

    public int ejecutarValidaciones(String usuario, String modelo, LocalDateTime fechaHora,
                                    String society, String personnelDivision, String fileDataJson) {
        Integer result = pgsql.queryForObject(
                "SELECT * FROM public.\"Enfoque_Validaciones\"(?, ?, ?, ?, ?, ?::json)",
                Integer.class,
                usuario, modelo, java.sql.Date.valueOf(fechaHora.toLocalDate()), society, personnelDivision, fileDataJson);
        return result == null ? 0 : result;
    }

    public List<Map<String, Object>> registrosInvalidos() {
        return pgsql.queryForList("SELECT * FROM public.\"Enfoque_RegistrosInvalidos\"()");
    }

    public List<Map<String, Object>> informacionCorreo() {
        return pgsql.queryForList("SELECT * FROM \"Enfoque_InformacionCorreo\"()");
    }

    /** Convierte texto en fecha aceptando dd/MM/yyyy, dd-MM-yyyy o yyyy-MM-dd. */
    public LocalDate parseDate(Object valor) {
        if (valor == null) {
            throw new IllegalArgumentException("El texto de la fecha no puede ser nulo o vacio.");
        }
        if (valor instanceof java.util.Date date) {
            return new java.sql.Date(date.getTime()).toLocalDate();
        }
        String texto = String.valueOf(valor).trim();
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("El texto de la fecha no puede ser nulo o vacio.");
        }
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(texto, format);
            } catch (Exception ignored) {
                // Probar el siguiente formato.
            }
        }
        throw new IllegalArgumentException(
                "No se pudo convertir el texto '" + texto + "' a un valor de fecha valido.");
    }

    private String asText(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean isEmptyRow(Object[] cells) {
        for (Object cell : cells) {
            if (cell != null && !String.valueOf(cell).isBlank()) {
                return false;
            }
        }
        return true;
    }
}
