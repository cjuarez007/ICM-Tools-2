package com.icmtools.shared.services;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * Controlador para las funcionalidades compartidas entre modulos.
 */
@RestController
@RequestMapping("/shared")
public class SharedController {

    @GetMapping("/successmessage")
    public Map<String, Object> getSuccessMessage(
            @RequestParam("pantalla") String pantalla,
            @RequestParam(value = "cantidadTotal", defaultValue = "0") int cantidadTotal) {
        return Map.of("d", 1, "r", getMessage(pantalla, "CargaCompleta", cantidadTotal));
    }

    /**
     * Genera un mensaje sin cantidades ni detalles de registros.
     * @param pantalla nombre de la pantalla
     * @param tipo tipo de mensaje
     * @return tabla HTML del resultado
     */
    public String getMessage(String pantalla, String tipo) {
        return getMessage(pantalla, tipo, List.of(), List.of(), 0, 0);
    }

    /**
     * Genera un mensaje con la cantidad de registros enviados.
     * @param pantalla nombre de la pantalla
     * @param tipo tipo de mensaje
     * @param cantidadRegistros cantidad de registros enviados
     * @return tabla HTML del resultado
     */
    public String getMessage(String pantalla, String tipo, int cantidadRegistros) {
        return getMessage(pantalla, tipo, List.of(), List.of(), cantidadRegistros, 0);
    }

    /**
     * Genera un mensaje con cantidades de registros enviados y erroneos.
     * @param pantalla nombre de la pantalla
     * @param tipo tipo de mensaje
     * @param cantidadRegistros cantidad de registros enviados
     * @param cantidadErroneos cantidad de registros erroneos
     * @return tabla HTML del resultado
     */
    public String getMessage(String pantalla, String tipo, int cantidadRegistros, int cantidadErroneos) {
        return getMessage(pantalla, tipo, List.of(), List.of(), cantidadRegistros, cantidadErroneos);
    }

    /**
     * Genera un mensaje con columnas y valores de ejemplo o registros invalidos.
     * @param pantalla nombre de la pantalla
     * @param tipo tipo de mensaje
     * @param columnas encabezados de las columnas
     * @param valores valores de ejemplo o filas separadas por {@code |}
     * @return tabla HTML del resultado
     */
    public String getMessage(String pantalla, String tipo, List<String> columnas, List<String> valores) {
        return getMessage(pantalla, tipo, columnas, valores, 0, 0);
    }

    /**
     * Genera un mensaje con detalles y cantidad de registros.
     * @param pantalla nombre de la pantalla
     * @param tipo tipo de mensaje
     * @param columnas encabezados de las columnas
     * @param valores valores de ejemplo o filas separadas por {@code |}
     * @param cantidadRegistros cantidad de registros enviados
     * @return tabla HTML del resultado
     */
    public String getMessage(String pantalla, String tipo, List<String> columnas, List<String> valores,
            int cantidadRegistros) {
        return getMessage(pantalla, tipo, columnas, valores, cantidadRegistros, 0);
    }

    /**
     * Genera los mensajes CargaCompleta, CargaParcial, ProcesoIncompleto,
     * SinImportacion, NominaInvalida, Duplicados, SinRegistros, RegistrosInvalidos
     * y Error; un tipo desconocido produce el mensaje general de error.
     * Los datos dinamicos se escapan para impedir que se interpreten como HTML.
     *
     * @param pantalla nombre de la pantalla
     * @param tipo tipo de mensaje, sin distinguir mayusculas
     * @param columnas encabezados; {@code null} equivale a una lista vacia
     * @param valores ejemplos o filas separadas por {@code |}; admite {@code null}
     * @param cantidadRegistros cantidad de registros enviados
     * @param cantidadErroneos cantidad de registros erroneos
     * @return tabla HTML del resultado
     * @throws NullPointerException si tipo es {@code null}
     */
    public String getMessage(String pantalla, String tipo, List<String> columnas, List<String> valores,
            int cantidadRegistros, int cantidadErroneos) {
        columnas = columnas == null ? List.of() : columnas;
        valores = valores == null ? List.of() : valores;
        String nombre = escape(pantalla);
        StringBuilder mensaje = new StringBuilder();
        int seccion = 1;
        String enviados = "Enviados: " + formatCount(cantidadRegistros);
        String insertados = ", Insertados: " + formatCount(cantidadRegistros - cantidadErroneos);
        String invalidos = ", Inválidos: " + formatCount(cantidadErroneos) + ".";
        String errorImportacion = "Error al ejecutar el proceso de importación.";

        switch (Objects.requireNonNull(tipo, "El tipo de mensaje es obligatorio").toLowerCase(Locale.ROOT)) {
            case "cargacompleta" -> {
                seccion = 3;
                appendRow(mensaje, "Ejecución Completada Exitosamente",
                        "Se ejecutó correctamente el proceso externo<br><strong>Carga de " + nombre + "</strong>.", false);
                if (cantidadRegistros > 0) {
                    appendRow(mensaje, "Cantidad de registros",
                            enviados + ", Insertados: " + formatCount(cantidadRegistros) + ".", false);
                }
            }
            case "cargaparcial" -> {
                seccion = 3;
                appendRow(mensaje, "Ejecución Parcial Completada",
                        "Se ejecutó parcialmente el proceso.<br><strong>Carga de " + nombre
                                + "</strong>.<br>Por favor revisa el archivo anexo de errores.", false);
                if (cantidadRegistros > 0) {
                    appendRow(mensaje, "Cantidad de registros", enviados + insertados + invalidos, false);
                }
            }
            case "procesoincompleto" -> {
                seccion = 3;
                appendRow(mensaje, "Proceso Incompleto",
                        "No fue posible concluir la <strong>Carga de " + nombre
                                + "</strong> debido a la detección de registros inválidos.<br/>Por favor revisa el archivo anexo de errores.",
                        false);
                if (cantidadRegistros > 0) {
                    appendRow(mensaje, "Cantidad de registros", enviados + invalidos, false);
                }
            }
            case "sinimportacion" -> {
                appendRow(mensaje, errorImportacion,
                        "No se encontró información válida en la <strong>Carga de " + nombre
                                + ".</strong><br>Por favor verifique la información del archivo.", false);
                if (cantidadRegistros > 0) {
                    appendRow(mensaje, "Cantidad de registros", enviados + insertados + invalidos, false);
                }
            }
            case "registrosinvalidos" -> {
                appendRow(mensaje, errorImportacion,
                        "Se encontró información inválida en la <strong>Carga de " + nombre
                                + ".</strong><br>Por favor verifique la información del archivo.", true);
                if (cantidadRegistros > 0) {
                    appendRow(mensaje, "Cantidad de registros", formatCount(cantidadRegistros), true);
                }
                if (!columnas.isEmpty() && !valores.isEmpty()) {
                    StringBuilder tabla = new StringBuilder(
                            "<table id='Table' class='table table-sm table-hover'><thead><tr>");
                    appendCells(tabla, columnas, "th");
                    tabla.append("</tr></thead><tbody>");
                    for (String fila : valores) {
                        tabla.append("<tr>");
                        appendCells(tabla, List.of(Objects.toString(fila, "").split("\\|", -1)), "td");
                        tabla.append("</tr>");
                    }
                    tabla.append("</tbody></table>");
                    appendRow(mensaje, "Registros inválidos", tabla.toString(), true);
                }
            }
            case "duplicados" -> {
                appendRow(mensaje, errorImportacion,
                        "Se encontraron registros duplicados en la <strong>Carga de " + nombre
                                + ".</strong><br>Por favor verifique la información del archivo.", false);
                if (cantidadRegistros > 0) {
                    appendRow(mensaje, "Cantidad de registros", enviados + insertados
                            + ", Duplicados: " + formatCount(cantidadErroneos) + ".", false);
                }
            }
            case "sinregistros" -> appendRow(mensaje, errorImportacion,
                    "No se encontraron registros en la <strong>Carga de " + nombre
                            + ".</strong><br>Por favor verifique el archivo.", false);
            case "nominainvalida" -> appendRow(mensaje, errorImportacion,
                    "El nombre del archivo del proceso de <br><strong>Carga de " + nombre
                            + "</strong> debe contener un CCNominas válido.<br>El nombre del archivo debe finalizar con un guion bajo y una clave de CCNomina (Ejemplo: NombreArchivo_118A.xlsx)",
                    false);
            case "error" -> {
                StringBuilder detalles = new StringBuilder(
                        "Se han presentado inconvenientes al ejecutar el proceso que carga el archivo."
                                + "<br><br>Por favor verifique la integridad de la información.<ul>");
                for (int i = 0; i < 2; i++) {
                    detalles.append("<li>El archivo debe contener solo ").append(columnas.size()).append(" columnas.</li>");
                }
                detalles.append("<li>Las columnas deben estar en el orden mencionado.</li>")
                        .append("<li>Ejemplo de archivo:</li><table style=\"width:400px;\"><tr>");
                appendCells(detalles, columnas, "th");
                detalles.append("</tr><tr>");
                appendCells(detalles, valores, "th");
                detalles.append("</tr></table></ul>");
                appendRow(mensaje, "Error al ejecutar el proceso de validación del archivo de " + nombre + ".",
                        detalles.toString(), true);
            }
            default -> appendRow(mensaje, errorImportacion,
                    "Ocurrió un problema con la carga del archivo de <strong>" + nombre + "</strong>.", false);
        }
        return tableBuilder(mensaje.toString(), seccion);
    }

    /**
     * Envuelve filas HTML de confianza en la tabla de respuesta.
     * @param elementList filas HTML ya construidas; no se escapan
     * @param section 1 para problemas, 2 para detalle por tienda, 3 para estatus
     * @return tabla HTML, o {@code null} si la seccion no esta definida
     */
    public String tableBuilder(String elementList, int section) {
        String encabezados = switch (section) {
            case 1 -> "<th>Problema</th><th>Detalles</th>";
            case 2 -> "<th>Problema</th><th>IDStore</th><th>Date</th><th>Value</th>";
            case 3 -> "<th>Estatus</th><th>Mensaje</th>";
            default -> null;
        };
        if (encabezados == null) {
            return null;
        }
        return "<table id='Table' class='table table-sm table-hover'><thead><tr>" + encabezados
                + "</tr></thead> <tbody> " + Objects.toString(elementList, "") + "</tbody> </table>";
    }

    /**
     * Agrega una fila con dos celdas que contienen HTML ya construido.
     * @param target acumulador de filas
     * @param titulo contenido de la primera celda
     * @param detalle contenido de la segunda celda
     * @param anchoDetalle usa proporcion 30/70 en lugar de 50/50
     */
    private void appendRow(StringBuilder target, String titulo, String detalle, boolean anchoDetalle) {
        target.append("<tr><td style='width:").append(anchoDetalle ? "30" : "50")
                .append("%;'>").append(titulo).append("</td><td style='width:")
                .append(anchoDetalle ? "70" : "50").append("%;'>").append(detalle).append("</td></tr>");
    }

    /**
     * Agrega celdas con contenido de texto escapado.
     * @param target acumulador HTML
     * @param valores contenido de las celdas
     * @param tag etiqueta de celda utilizada internamente
     */
    private void appendCells(StringBuilder target, List<String> valores, String tag) {
        for (String valor : valores) {
            target.append('<').append(tag).append('>').append(escape(valor))
                    .append("</").append(tag).append('>');
        }
    }

    /**
     * Escapa texto dinamico para incluirlo en HTML.
     * @param value texto original
     * @return texto escapado; cadena vacia para {@code null}
     */
    private String escape(String value) {
        return HtmlUtils.htmlEscape(Objects.toString(value, ""));
    }

    /**
     * Formatea enteros con separadores de miles para mensajes en espanol de Mexico.
     * @param count cantidad
     * @return cantidad formateada sin decimales
     */
    private String formatCount(int count) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX")).format(count);
    }
}
