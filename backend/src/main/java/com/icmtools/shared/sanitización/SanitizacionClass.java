package com.icmtools.shared.sanitización;

import java.sql.SQLException;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import com.icmtools.backend.appcode.Log;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Component
public class SanitizacionClass {
    private static final List<String> ALLOWED_MODULOS = List.of(
            "Categoria\\EmpleadosActivos\\Final",
            "Categoria\\EmpleadosActivos\\Inicial",
            "Categoria\\MetaCategoria",
            "Categoria\\MontoDistribuible",
            "Categoria\\PorcentajeVenta",
            "Categoria\\VentaMonto",
            "Categoria\\VentaUnidades",
            "BonosTransporte",
            "Clasificaciones",
            "EmpleadosLideres",
            "Enfoque",
            "Excepciones",
            "ExcepcionesTiendas",
            "IncentivoCerveza\\CategoriaMontosMetas",
            "IncentivoCerveza\\CategoriaMontosVentas",
            "IncentivoCerveza\\ConfiguracionPorcentajeVentas",
            "IncentivoCerveza\\ConfiguracionDistribuciones",
            "IncentivoCerveza\\HistEmpleadosActivos\\Inicial",
            "IncentivoCerveza\\HistEmpleadosActivos\\Final",
            "MultiTiendaVariable\\Entrada",
            "MultiTiendaVariable\\EntradaEnfoque",
            "MultiTiendaVariable\\EntradaVentas",
            "Multi_Tienda_Fijo_Entrada",
            "PagosManuales",
            "Tiendas",
            "TiendasGanadoras",
            "Servicios\\CuotaServicio",
            "Servicios\\VentaServicios",
            "VentaSugerida\\Metas",
            "VentaSugerida\\ImportVentas");

    private final Log log;

    public SanitizacionClass(@Lazy Log log) {
        this.log = log;
    }

    public String[] sanitizePathComponents(String fileType, String extension) {
        try {
            String safeExtension = getSafeExtension(extension);
            if ("INVALID".equals(safeExtension)) {
                log.insertLog("Sanitize", "Excepcion Controlada", "Extension de archivo incorrecta.");
                throw new InvalidPathComponentException("Extensión no Permitida");
            }

            String safeFileType = getSafeModulo(fileType);
            if ("INVALID".equals(safeFileType)) {
                throw new InvalidPathComponentException("FileType no Permitido");
            }
            return new String[] {safeFileType, safeExtension};
        } catch (InvalidPathComponentException ex) {
            throw ex;
        } catch (SQLException | RuntimeException ex) {
            try {
                log.insertLog("SanitizeController", "Error critico",
                        "Ocurrio un error al sanitizar los parametros para construir el path.");
            } catch (SQLException | RuntimeException logError) {
                if (ex != logError) {
                    ex.addSuppressed(logError);
                }
            }
            throw new IllegalStateException("Error interno al procesar la ruta del archivo.", ex);
        }
    }

    String getSafeModulo(String input) {
        for (String modulo : ALLOWED_MODULOS) {
            if (modulo.equalsIgnoreCase(input)) {
                return modulo;
            }
        }
        return "INVALID";
    }

    public String getSafeExtension(String input) {
        return switch (input.toLowerCase(Locale.ROOT).trim()) {
            case ".csv" -> ".csv";
            case ".xlsx" -> ".xlsx";
            case ".xls" -> ".xls";
            default -> "INVALID";
        };
    }

    public double textoADouble(String valor) {
        if (valor == null) {
            return 0d;
        }
        String text = valor.trim();
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.getDefault(Locale.Category.FORMAT));
        if (text.equals(symbols.getNaN())) {
            return Double.NaN;
        }
        if (text.equals(symbols.getInfinity()) || text.equals("+" + symbols.getInfinity())) {
            return Double.POSITIVE_INFINITY;
        }
        if (text.equals("-" + symbols.getInfinity())) {
            return Double.NEGATIVE_INFINITY;
        }
        String decimal = String.valueOf(symbols.getDecimalSeparator());
        String grouping = String.valueOf(symbols.getGroupingSeparator());
        String integer = "[0-9]+(?:" + Pattern.quote(grouping) + "[0-9]*)*";
        String pattern = "[+-]?(?:" + integer + "(?:" + Pattern.quote(decimal) + "[0-9]*)?"
                + "|" + Pattern.quote(decimal) + "[0-9]+)(?:[eE][+-]?[0-9]+)?";
        if (!text.matches(pattern)) {
            return 0d;
        }
        String normalized = text.replace(grouping, "").replace(decimal, ".");
        try {
            double result = Double.parseDouble(normalized);
            return Double.isInfinite(result) ? 0d : result;
        } catch (NumberFormatException ex) {
            return 0d;
        }
    }

    private static class InvalidPathComponentException extends IllegalArgumentException {
        InvalidPathComponentException(String message) {
            super(message);
        }
    }
}
