package com.icmtools.enfoque.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import java.util.Arrays;
import java.util.Objects;
import com.icmtools.files.application.services.FileService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import com.icmtools.enfoque.dto.RegistroEnfoque;
import com.icmtools.enfoque.application.service.EnfoqueController.FechaEnfoque;
import com.icmtools.integrations.application.services.IcmTableService;

/**
 * Logica de Enfoque: importa los catalogos del modelo ICM (BulkInserts del
 * legado), convierte el Excel a JSON y ejecuta las funciones de PostgreSQL
 * Enfoque_Validaciones, Enfoque_RegistrosInvalidos y Enfoque_InformacionCorreo
 * (mismas que el controller legado).
 */
@Service
public class EnfoqueService {

    private static final List<String> COLUMNAS = List.of("IDStore", "Date", "Value");
    public static final String ERROR_ARCHIVO_VACIO = "<tr><td>Archivo vacío</td><td>El archivo está vacío.</td></tr>";

    public static Object[][] leerArchivo(FileService files, String extension, String correo) throws IOException {
        Object[][] filas = files.getExcelArray("Enfoque", extension, correo, false);
        if (".xlsx".equals(extension) && filas != null) {
            int ancho = 0;
            for (Object[] fila : filas) {
                for (int c = fila.length - 1; c >= ancho; c--) {
                    if (!Objects.toString(fila[c], "").isBlank()) {
                        ancho = c + 1;
                        break;
                    }
                }
            }
            for (int i = 0; i < filas.length; i++) {
                if (filas[i].length != ancho) filas[i] = Arrays.copyOf(filas[i], ancho);
            }
        }
        return normalizarCabeceraCsv(filas, extension);
    }

    public static Object[][] normalizarCabeceraCsv(Object[][] filas, String extension) {
        if (".csv".equals(extension) && filas != null && filas.length > 0 && filas[0].length > 0
                && filas[0][0] instanceof String titulo && titulo.startsWith("\uFEFF")) {
            filas[0][0] = titulo.substring(1).trim();
            // Una copia del encabezado puede haber sobrevivido a la deduplicación por el BOM.
            return java.util.stream.IntStream.range(0, filas.length)
                    .filter(i -> i == 0 || !Arrays.equals(filas[0], filas[i]))
                    .mapToObj(i -> filas[i]).toArray(Object[][]::new);
        }
        return filas;
    }

    public static Map<String, Object> validarArchivo(FileService files, Object[][] filas) {
        String error = errorPlantilla(files, filas, COLUMNAS, true);
        if (!error.isEmpty()) return resultadoValidacion(error);
        StringBuilder tipos = new StringBuilder();
        for (int i = 1; i < filas.length; i++) {
            for (int c = 0; c < COLUMNAS.size(); c++) {
                String valor = Objects.toString(filas[i][c], "").trim();
                if (valor.isEmpty()) continue;
                if (c == 1) {
                    try {
                        FechaEnfoque.parse(valor);
                    } catch (DateTimeParseException ex) {
                        tipos.append("<tr><td>Formato incorrecto en Fila #").append(i + 1)
                                .append("</td><td>El valor en la columna <strong>Date</strong> debe ser una fecha válida en formato ")
                                .append(FechaEnfoque.FORMATOS_ADMITIDOS).append(".</td></tr>");
                    }
                } else if (valor.length() > 100) {
                    tipos.append("<tr><td>Formato incorrecto en Fila #").append(i + 1)
                            .append("</td><td>El IDPlaza no debe superar los 100 caracteres.</td></tr>");
                }
            }
        }
        return resultadoValidacion(tipos.isEmpty() ? camposFaltantes(filas, COLUMNAS) : tipos.toString());
    }

    public static String errorPlantilla(FileService files, Object[][] filas, List<String> columnas,
                                        boolean faltantesComoTitulosIncorrectos) {
        if (filas == null || filas.length <= 1) return ERROR_ARCHIVO_VACIO;
        List<String> encabezados = Arrays.stream(filas[0]).map(v -> files.quitarAcentos(Objects.toString(v, "")).trim()).toList();
        if (encabezados.size() > columnas.size()
                || (!faltantesComoTitulosIncorrectos && encabezados.size() < columnas.size())) {
            return "<tr><td>Cantidad incorrecta de columnas</td><td>El archivo contiene " + encabezados.size()
                    + " columnas, por favor corrija a " + columnas.size() + " columnas: <b>"
                    + String.join(", ", columnas) + "</b>, y vuelva a intentar la carga.</td></tr>";
        }
        for (int c = 0; c < columnas.size(); c++) {
            if (c >= encabezados.size() || !columnas.get(c).equalsIgnoreCase(encabezados.get(c))) {
                return "<tr><td>Nombres de columnas incorrectos</td><td>El archivo no contiene los nombres de columnas correctos, por favor corrija a los títulos esperados: <b>"
                        + String.join(", ", columnas) + "</b>, y vuelva a intentar la carga.</td></tr>";
            }
        }
        return "";
    }

    public static String camposFaltantes(Object[][] filas, List<String> columnas) {
        StringBuilder errores = new StringBuilder();
        for (int i = 1; i < filas.length; i++) {
            int faltantes = 0;
            for (int c = 0; c < columnas.size(); c++) {
                if (Objects.toString(filas[i][c], "").trim().isEmpty()) faltantes++;
            }
            if (faltantes > 0 && faltantes < columnas.size()) {
                errores.append("<tr><td>Datos incompletos en Fila #").append(i)
                        .append("</td><td>La fila debe tener todas sus celdas con información o estar completamente vacía.</td></tr>");
            }
        }
        return errores.toString();
    }

    public static Map<String, Object> resultadoValidacion(String error) {
        return Map.of("d", error.isEmpty() ? true : "<table>" + error + "</table>");
    }

    private static final DateTimeFormatter JSON_DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss");

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transaccion;
    private final IcmTableService icm;
    private final boolean actualizarCatalogos;
    private final ObjectMapper objectMapper;


    public EnfoqueService(
            JdbcTemplate jdbcTemplate,
            PlatformTransactionManager transactionManager,
            IcmTableService icm,
            ObjectMapper objectMapper,
            @Value("${icmtools.enfoque.actualizar-catalogos:false}")
            boolean actualizarCatalogos) {

        this.jdbcTemplate = jdbcTemplate;
        this.transaccion = new TransactionTemplate(transactionManager);
        this.icm = icm;
        this.objectMapper = objectMapper;
        this.actualizarCatalogos = actualizarCatalogos;
    }

    /**
     * Copia los catalogos del modelo ICM hacia PostgreSQL (BulkInserts del
     * legado): CatEnfoqueTipos -> Enfoque_CatEnfoqueTipos y
     * CfgStoreHierarchy -> Enfoque_CfgStoreHierarchy.
     */
    public void importarCatalogosEnfoque(String modelo) {
        if (!actualizarCatalogos) {
            return;
        }

        String tipos = icm.getTableAsJson("CatEnfoqueTipos", List.of("Codigo", "Descripcion"), modelo);
        String tiendas = icm.getTableAsJson("CfgStoreHierarchy", List.of("IDStore", "IDSociety", "IDPersonalDivision"), modelo);
        transaccion.executeWithoutResult(status -> {
            jdbcTemplate.execute("TRUNCATE TABLE public.\"Enfoque_CatEnfoqueTipos\", public.\"Enfoque_CfgStoreHierarchy\"");
            jdbcTemplate.update("""
                    INSERT INTO public."Enfoque_CatEnfoqueTipos" ("Codigo", "Descripcion")
                    SELECT "Codigo", "Descripcion" FROM json_populate_recordset(NULL::public."Enfoque_CatEnfoqueTipos", ?::json)
                    """, tipos);
            jdbcTemplate.update("""
                    INSERT INTO public."Enfoque_CfgStoreHierarchy" ("IDStore", "IDSociety", "IDPersonalDivision")
                    SELECT "IDStore", "IDSociety", "IDPersonalDivision" FROM json_populate_recordset(NULL::public."Enfoque_CfgStoreHierarchy", ?::json)
                    """, tiendas);
        });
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
        Integer result = jdbcTemplate.queryForObject(
                "SELECT * FROM public.\"Enfoque_Validaciones\"(?, ?, ?, ?, ?, ?::json)",
                Integer.class,
                usuario, modelo, java.sql.Date.valueOf(fechaHora.toLocalDate()), society, personnelDivision, fileDataJson);
        return result == null ? 0 : result;
    }

    public List<Map<String, Object>> registrosInvalidos() {
        return jdbcTemplate.queryForList("SELECT * FROM public.\"Enfoque_RegistrosInvalidos\"()");
    }

    public List<Map<String, Object>> informacionCorreo() {
        return jdbcTemplate.queryForList("SELECT * FROM \"Enfoque_InformacionCorreo\"()");
    }

    /** Convierte la columna Date con los formatos admitidos por Enfoque. */
    public LocalDate parseDate(Object valor) {
        if (valor == null) {
            throw new IllegalArgumentException("El texto de la fecha no puede ser nulo o vacio.");
        }
        String texto = String.valueOf(valor).trim();
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("El texto de la fecha no puede ser nulo o vacio.");
        }
        try {
            return FechaEnfoque.parse(texto);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("La columna Date requiere una fecha válida en formato "
                    + FechaEnfoque.FORMATOS_ADMITIDOS + ".", ex);
        }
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
