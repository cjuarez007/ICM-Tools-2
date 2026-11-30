package com.icmtools.share;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/shared")
public class ShareController {

    @GetMapping("/successmessage")
    public Map<String, Object> getSuccessMessage(
            @RequestParam("pantalla") String pantalla,
            @RequestParam(value = "cantidadTotal", defaultValue = "0") int cantidadTotal) {

        String mensaje = getMessage(pantalla, "CargaCompleta", cantidadTotal);
        return Map.of("d", 1, "r", mensaje);
    }

    public String getMessage(String pantalla, String tipo) {
        return getMessage(pantalla, tipo, null, null, 0, 0);
    }

    public String getMessage(String pantalla, String tipo, int cantidadRegistros) {
        return getMessage(pantalla, tipo, null, null, cantidadRegistros, 0);
    }

    public String getMessage(String pantalla, String tipo,
                             int cantidadRegistros, int cantidadErroneos) {
        return getMessage(pantalla, tipo, null, null,
                cantidadRegistros, cantidadErroneos);
    }

    public String getMessage(String pantalla, String tipo,
                             List<String> columnas, List<String> valores) {
        return getMessage(pantalla, tipo, columnas, valores, 0, 0);
    }

    public String getMessage(String pantalla, String tipo,
                             List<String> columnas, List<String> valores,
                             int cantidadRegistros) {
        return getMessage(pantalla, tipo, columnas, valores,
                cantidadRegistros, 0);
    }

    public String getMessage(String pantalla, String tipo,
                             List<String> columnas, List<String> valores,
                             int cantidadRegistros, int cantidadErroneos) {
        StringBuilder mensaje = new StringBuilder();
        int seccion = 1;
        String normalizedType = tipo == null ? "" : tipo.toLowerCase(Locale.ROOT);

        switch (normalizedType) {
            case "cargacompleta" -> {
                seccion = 3;
                mensaje.append("<tr><td style='width:50%;'>Ejecución Completada Exitosamente</td>")
                        .append("<td style='width:50%;'>Se ejecutó correctamente el proceso externo")
                        .append("<br><strong>Carga de ").append(pantalla).append("</strong>.</td></tr>");
                if (cantidadRegistros > 0) {
                    mensaje.append("<tr><td style='width:50%;'>Cantidad de registros</td>")
                            .append("<td style='width:50%;'>Enviados: ")
                            .append(formattedNumber(cantidadRegistros))
                            .append(", Insertados: ")
                            .append(formattedNumber(cantidadRegistros))
                            .append(".</td></tr>");
                }
            }
            case "cargaparcial" -> {
                seccion = 3;
                mensaje.append("<tr><td style='width:50%;'>Ejecución Parcial Completada</td>")
                        .append("<td style='width:50%;'>Se ejecutó parcialmente el proceso.")
                        .append("<br><strong>Carga de ").append(pantalla).append("</strong>.")
                        .append("<br>Por favor revisa el archivo anexo de errores.</td></tr>");
                if (cantidadRegistros > 0) {
                    int insertados = cantidadRegistros - cantidadErroneos;
                    mensaje.append("<tr><td style='width:50%;'>Cantidad de registros</td>")
                            .append("<td style='width:50%;'>Enviados: ")
                            .append(formattedNumber(cantidadRegistros))
                            .append(", Insertados: ").append(formattedNumber(insertados))
                            .append(", Inválidos: ").append(formattedNumber(cantidadErroneos))
                            .append(".</td></tr>");
                }
            }
            case "procesoincompleto" -> {
                seccion = 3;
                mensaje.append("<tr><td style='width:50%;'>Proceso Incompleto</td>")
                        .append("<td style='width:50%;'>No fue posible concluir la <strong>Carga de ")
                        .append(pantalla).append("</strong> debido a la detección de registros inválidos.")
                        .append("<br/>Por favor revisa el archivo anexo de errores.</td></tr>");
                if (cantidadRegistros > 0) {
                    mensaje.append("<tr><td style='width:50%;'>Cantidad de registros</td>")
                            .append("<td style='width:50%;'>Enviados: ")
                            .append(formattedNumber(cantidadRegistros))
                            .append(", Inválidos: ").append(formattedNumber(cantidadErroneos))
                            .append(".</td></tr>");
                }
            }
            case "sinimportacion" -> {
                mensaje.append("<tr><td style='width:50%;'>Error al ejecutar el proceso de importación.</td>")
                        .append("<td style='width:50%;'>No se encontró información válida en la ")
                        .append("<strong>Carga de ").append(pantalla).append(".</strong>")
                        .append("<br>Por favor verifique la información del archivo.</td></tr>");
                if (cantidadRegistros > 0) {
                    mensaje.append("<tr><td style='width:50%;'>Cantidad de registros</td>")
                            .append("<td style='width:50%;'>Enviados: ")
                            .append(formattedNumber(cantidadRegistros))
                            .append(", Insertados: ").append(formattedNumber(cantidadRegistros - cantidadErroneos))
                            .append(", Inválidos: ").append(formattedNumber(cantidadErroneos))
                            .append(".</td></tr>");
                }
            }
            case "duplicados" -> {
                mensaje.append("<tr><td style='width:50%;'>Error al ejecutar el proceso de importación.</td>")
                        .append("<td style='width:50%;'>Se encontraron registros duplicados en la ")
                        .append("<strong>Carga de ").append(pantalla).append(".</strong>")
                        .append("<br>Por favor verifique la información del archivo.</td></tr>");
                if (cantidadRegistros > 0) {
                    mensaje.append("<tr><td style='width:50%;'>Cantidad de registros</td>")
                            .append("<td style='width:50%;'>Enviados: ")
                            .append(formattedNumber(cantidadRegistros))
                            .append(", Insertados: ").append(formattedNumber(cantidadRegistros - cantidadErroneos))
                            .append(", Duplicados: ").append(formattedNumber(cantidadErroneos))
                            .append(".</td></tr>");
                }
            }
            case "sinregistros" -> {
                mensaje.append("<tr><td style='width:50%;'>Error al ejecutar el proceso de importación.</td>")
                        .append("<td style='width:50%;'>No se encontraron registros en la ")
                        .append("<strong>Carga de ").append(pantalla).append(".</strong>")
                        .append("<br>Por favor verifique el archivo.</td></tr>");
            }
            case "nominainvalida" -> {
                mensaje.append("<tr><td style='width:50%;'>Error al ejecutar el proceso de importación.</td>")
                        .append("<td style='width:50%;'>El nombre del archivo del proceso de <br>")
                        .append("<strong>Carga de ").append(pantalla).append("</strong> debe contener un CCNominas válido.")
                        .append("<br>El nombre del archivo debe finalizar con un guion bajo y una clave de CCNomina")
                        .append(" (Ejemplo: NombreArchivo_118A.xlsx)</td></tr>");
            }
            case "registrosinvalidos" -> {
                appendInvalidRecords(mensaje, pantalla, columnas, valores, cantidadRegistros);
            }
            case "error" -> {
                appendErrorExample(mensaje, pantalla, columnas, valores);
            }
            default -> {
                mensaje.append("<tr><td style='width:50%;'>Error al ejecutar el proceso de importación.</td>")
                        .append("<td style='width:50%;'>Ocurrió un problema con la carga del archivo de ")
                        .append("<strong>").append(pantalla).append("</strong>.</td></tr>");
            }
        }

        return tableBuilder(mensaje.toString(), seccion);
    }

    public List<String> getListaExcel(Object[][] excelArray) {
        if (excelArray == null || excelArray.length < 2) {
            return List.of();
        }

        List<String> result = new java.util.ArrayList<>();
        for (int row = 1; row < excelArray.length; row++) {
            if (excelArray[row].length > 0 && excelArray[row][0] != null) {
                result.add(excelArray[row][0].toString());
            }
        }
        return result;
    }

    public String tableBuilder(String elementList, int section) {
        String elementTable;
        switch (section) {
            case 1 -> elementTable = "<table id='Table' class='table table-sm table-hover'>"
                    + "<thead><tr><th>Problema</th><th>Detalles</th></tr></thead>"
                    + "<tbody>" + elementList + "</tbody></table>";
            case 2 -> elementTable = "<table id='Table' class='table table-sm table-hover'>"
                    + "<thead><tr><th>Problema</th><th>IDStore</th><th>Date</th><th>Value</th></tr></thead>"
                    + "<tbody>" + elementList + "</tbody></table>";
            case 3 -> elementTable = "<table id='Table' class='table table-sm table-hover'>"
                    + "<thead><tr><th>Estatus</th><th>Mensaje</th></tr></thead>"
                    + "<tbody>" + elementList + "</tbody></table>";
            default -> elementTable = null;
        }
        return elementTable;
    }

    private void appendInvalidRecords(StringBuilder mensaje, String pantalla,
                                      List<String> columnas, List<String> valores,
                                      int cantidadRegistros) {
        mensaje.append("<tr><td style='width:30%;'>Error al ejecutar el proceso de importación.</td>")
                .append("<td style='width:70%;'>Se encontró información inválida en la <strong>Carga de ")
                .append(pantalla).append(".</strong><br>Por favor verifique la información del archivo.</td></tr>");
        if (cantidadRegistros > 0) {
            mensaje.append("<tr><td style='width:30%;'>Cantidad de registros</td>")
                    .append("<td style='width:70%;'>").append(formattedNumber(cantidadRegistros))
                    .append("</td></tr>");
        }
        if (columnas != null && valores != null && !columnas.isEmpty() && !valores.isEmpty()) {
            mensaje.append("<tr><td style='width:30%;'>Registros inválidos</td><td style='width:70%;'>")
                    .append("<table id='Table' class='table table-sm table-hover'><thead></thead><tr>");
            for (String columna : columnas) {
                mensaje.append("<th>").append(escapeHtml(columna)).append("</th>");
            }
            mensaje.append("</tr><tbody>");
            for (String fila : valores) {
                mensaje.append("<tr>");
                for (String valor : fila.split("\\|", -1)) {
                    mensaje.append("<td>").append(escapeHtml(valor)).append("</td>");
                }
                mensaje.append("</tr>");
            }
            mensaje.append("</tbody></table></td></tr>");
        }
    }

    private void appendErrorExample(StringBuilder mensaje, String pantalla,
                                    List<String> columnas, List<String> valores) {
        mensaje.append("<tr><td style='width:30%;'>Error al ejecutar el proceso de validación del archivo de ")
                .append(pantalla).append(".</td><td style='width:70%;'>")
                .append("Se han presentado inconvenientes al ejecutar el proceso que carga el archivo.")
                .append("<br><br>Por favor verifique la integridad de la información.<ul>");
        int columnCount = columnas == null ? 0 : columnas.size();
        mensaje.append("<li>El archivo debe contener solo ").append(columnCount).append(" columnas.</li>")
                .append("<li>Las columnas deben estar en el orden mencionado.</li>")
                .append("<li>Ejemplo de archivo:</li><table style='width:400px;'><tr>");
        if (columnas != null) {
            for (String columna : columnas) {
                mensaje.append("<th>").append(escapeHtml(columna)).append("</th>");
            }
        }
        mensaje.append("</tr><tr>");
        if (valores != null) {
            for (String valor : valores) {
                mensaje.append("<th>").append(escapeHtml(valor)).append("</th>");
            }
        }
        mensaje.append("</tr></table></ul></td></tr>");
    }

    private String formattedNumber(int value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}