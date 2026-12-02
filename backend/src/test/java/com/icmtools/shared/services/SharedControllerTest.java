package com.icmtools.shared.services;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SharedControllerTest {

    private final SharedController controller = new SharedController();

    @Test
    void servesSuccessMessageAtTheSharedUrl() throws Exception {
        MockMvcBuilders.standaloneSetup(controller).build()
                .perform(get("/shared/successmessage").param("pantalla", "Enfoque").param("cantidadTotal", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.d").value(1))
                .andExpect(jsonPath("$.r").value(containsString("Carga de Enfoque")))
                .andExpect(jsonPath("$.r").value(containsString("Enviados: 3, Insertados: 3.")));
    }

    @ParameterizedTest
    @CsvSource({
            "CargaCompleta,Ejecución Completada Exitosamente,Estatus",
            "CARGAPARCIAL,Ejecución Parcial Completada,Estatus",
            "ProcesoIncompleto,Proceso Incompleto,Estatus",
            "SinImportacion,No se encontró información válida,Problema",
            "RegistrosInvalidos,Se encontró información inválida,Problema",
            "Duplicados,Se encontraron registros duplicados,Problema",
            "SinRegistros,No se encontraron registros,Problema",
            "NominaInvalida,CCNominas válido,Problema",
            "Error,Ejemplo de archivo,Problema",
            "Desconocido,Ocurrió un problema,Problema"
    })
    void buildsEveryMessageType(String tipo, String expected, String heading) {
        String html = controller.getMessage("Tiendas Ganadoras", tipo);
        assertTrue(html.contains(expected));
        assertTrue(html.contains("<th>" + heading + "</th>"));
        assertTrue(html.contains("Tiendas Ganadoras"));
    }

    @Test
    void overloadsDelegateWithZeroCountsAndEmptyLists() {
        var columns = List.of("Tienda");
        var values = List.of("123");
        assertEquals(controller.getMessage("Pantalla", "CargaParcial", null, null, 0, 0),
                controller.getMessage("Pantalla", "CargaParcial"));
        assertEquals(controller.getMessage("Pantalla", "CargaParcial", null, null, 10, 0),
                controller.getMessage("Pantalla", "CargaParcial", 10));
        assertEquals(controller.getMessage("Pantalla", "CargaParcial", null, null, 10, 2),
                controller.getMessage("Pantalla", "CargaParcial", 10, 2));
        assertEquals(controller.getMessage("Pantalla", "Error", columns, values, 0, 0),
                controller.getMessage("Pantalla", "Error", columns, values));
        assertEquals(controller.getMessage("Pantalla", "RegistrosInvalidos", columns, values, 10, 0),
                controller.getMessage("Pantalla", "RegistrosInvalidos", columns, values, 10));
    }

    @Test
    void formatsCountsAndComputesInsertedRows() {
        String html = controller.getMessage("Tiendas", "CargaParcial", 1234, 34);
        assertTrue(html.contains("Enviados: 1,234, Insertados: 1,200, Inválidos: 34."));
        assertTrue(controller.getMessage("Tiendas", "CargaCompleta", 1234)
                .contains("Enviados: 1,234, Insertados: 1,234."));
        assertTrue(controller.getMessage("Tiendas", "Duplicados", 10, 3)
                .contains("Enviados: 10, Insertados: 7, Duplicados: 3."));
        assertFalse(controller.getMessage("Tiendas", "CargaParcial").contains("Cantidad de registros"));
    }

    @Test
    void buildsInvalidRowsIncludingTrailingEmptyCellsAndEscapesData() {
        String html = controller.getMessage("<script>", "RegistrosInvalidos",
                List.of("<Tienda>", "Concurso"), List.of("<img>|", "A&B|2"), 2, 2);
        assertTrue(html.contains("&lt;script&gt;"));
        assertTrue(html.contains("<th>&lt;Tienda&gt;</th>"));
        assertTrue(html.contains("<td>&lt;img&gt;</td><td></td>"));
        assertTrue(html.contains("<td>A&amp;B</td><td>2</td>"));
        assertFalse(html.contains("<script>"));
    }

    @Test
    void escapesExampleValuesAndAcceptsMissingDetails() {
        assertTrue(controller.getMessage("Pantalla", "Error", List.of("<Columna>"), List.of("<Valor>"))
                .contains("<th>&lt;Valor&gt;</th>"));
        assertFalse(controller.getMessage("Pantalla", "RegistrosInvalidos")
                .contains("<td>Registros inválidos</td>"));
    }

    @Test
    void supportsAllTableSectionsAndPreservesTrustedRows() {
        String row = "<tr><td>Dato</td></tr>";
        for (int section = 1; section <= 3; section++) {
            assertTrue(controller.tableBuilder(row, section).contains(row));
        }
        assertTrue(controller.tableBuilder(row, 2)
                .contains("<th>IDStore</th><th>Date</th><th>Value</th>"));
        assertNull(controller.tableBuilder(row, 0));
    }
}
