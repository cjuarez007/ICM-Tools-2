package com.icmtools.shared.sanitización;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.sql.SQLException;
import java.util.Locale;

import com.icmtools.backend.appcode.Log;
import org.junit.jupiter.api.Test;

class SanitizacionClassTest {
    private final Log log = mock(Log.class);
    private final SanitizacionClass sanitizacion = new SanitizacionClass(log);

    @Test
    void normalizesAllowedModulesAndExtensions() {
        assertArrayEquals(new String[] {"Categoria\\EmpleadosActivos\\Final", ".xlsx"},
                sanitizacion.sanitizePathComponents("categoria\\empleadosactivos\\final", " .XLSX "));
        assertArrayEquals(new String[] {"BonosTransporte", ".xls"},
                sanitizacion.sanitizePathComponents("BONOSTRANSPORTE", ".XLS"));
        assertArrayEquals(new String[] {"BonosTransporte", ".csv"},
                sanitizacion.sanitizePathComponents("BonosTransporte", ".csv"));
        verifyNoInteractions(log);
    }

    @Test
    void rejectsUnsupportedExtensionBeforeModuleAndRecordsControlledError() throws Exception {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> sanitizacion.sanitizePathComponents("invalid", "csv"));
        assertEquals("Extensión no Permitida", ex.getMessage());
        verify(log).insertLog("Sanitize", "Excepcion Controlada", "Extension de archivo incorrecta.");
    }

    @Test
    void rejectsUnapprovedAndTraversalModules() {
        for (String module : new String[] {"..\\BonosTransporte", "Categoria/EmpleadosActivos/Final",
                " BonosTransporte ", "Inventado"}) {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> sanitizacion.sanitizePathComponents(module, ".csv"));
            assertEquals("FileType no Permitido", ex.getMessage());
        }
        verifyNoInteractions(log);
    }

    @Test
    void reportsUnexpectedErrorsAndRetainsCause() throws Exception {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> sanitizacion.sanitizePathComponents("BonosTransporte", null));
        assertEquals("Error interno al procesar la ruta del archivo.", ex.getMessage());
        assertInstanceOf(NullPointerException.class, ex.getCause());
        verify(log).insertLog("SanitizeController", "Error critico",
                "Ocurrio un error al sanitizar los parametros para construir el path.");
    }

    @Test
    void preservesSecondaryLoggingFailure() throws Exception {
        doThrow(new SQLException("unavailable"), new SQLException("still unavailable"))
                .when(log).insertLog(anyString(), anyString(), anyString());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> sanitizacion.sanitizePathComponents("BonosTransporte", ".exe"));
        assertInstanceOf(SQLException.class, ex.getCause());
        assertEquals(1, ex.getCause().getSuppressed().length);
    }

    @Test
    void preservesOriginalErrorWhenLoggingRethrowsSameException() throws Exception {
        doThrow(new SQLException("unavailable")).when(log).insertLog(anyString(), anyString(), anyString());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> sanitizacion.sanitizePathComponents("BonosTransporte", ".exe"));
        assertInstanceOf(SQLException.class, ex.getCause());
    }

    @Test
    void convertsNumbersAndReturnsZeroForInvalidValues() {
        Locale previous = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.US);
            assertEquals(1234.5, sanitizacion.textoADouble(" 1,234.5 "));
            assertEquals(-0.25, sanitizacion.textoADouble("-.25"));
            assertEquals(1200d, sanitizacion.textoADouble("+1.2e+3"));
            assertEquals(0d, sanitizacion.textoADouble(null));
            assertEquals(0d, sanitizacion.textoADouble(""));
            assertEquals(0d, sanitizacion.textoADouble("12xyz"));
            assertEquals(0d, sanitizacion.textoADouble("1e9999"));
            Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY);
            assertEquals(1234.5, sanitizacion.textoADouble("1.234,5"));
            assertEquals(0.5, sanitizacion.textoADouble(",5"));
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, previous);
        }
    }
}
