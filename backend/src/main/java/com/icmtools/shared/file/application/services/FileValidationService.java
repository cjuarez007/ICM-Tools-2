
package com.icmtools.shared.file.application.services;

import com.icmtools.security.domain.entities.User;
import com.icmtools.shared.file.application.dto.FileOperationResponse;
import com.icmtools.shared.file.application.reader.FileContentReader;
import com.icmtools.shared.file.application.importer.FileImporter;
import com.icmtools.shared.file.application.importer.FileImporterFactory;
import com.icmtools.shared.file.application.reader.FileReaderFactory;
import com.icmtools.shared.file.infrastructure.config.ColumnDefinition;
import com.icmtools.shared.file.infrastructure.config.FileOperationConfig;
import com.icmtools.shared.file.infrastructure.config.FileOperationRegistry;
import com.icmtools.shared.file.infrastructure.config.FileValidationConfig;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FileValidationService {

    private static final int MAX_ERRORS = 50;

    private final FileStorageService fileStorageService;
    private final FileReaderFactory fileReaderFactory;
    private final FileOperationRegistry fileOperationRegistry;
    private final FileImporterFactory fileImporterFactory;

    public FileValidationService(
            FileStorageService fileStorageService,
            FileReaderFactory fileReaderFactory,
            FileOperationRegistry fileOperationRegistry,
            FileImporterFactory fileImporterFactory) {

        this.fileStorageService = fileStorageService;
        this.fileReaderFactory = fileReaderFactory;
        this.fileOperationRegistry = fileOperationRegistry;
        this.fileImporterFactory = fileImporterFactory;
    }

    public FileOperationResponse validateFile(
            String pantalla,
            User user,
            String sociedad,
            String divisionPersonal) throws Exception {

        Optional<Path> file = fileStorageService.findFile(
                pantalla,
                user.email()
        );

        if (file.isEmpty()) {
            return new FileOperationResponse(
                    false,
                    "No se pudo cargar el documento porque no existe en la carpeta del servidor.",
                    null,
                    null
            );
        }

        String extension = file.get().getFileName().toString()
                .substring(file.get().getFileName().toString().lastIndexOf('.'))
                .toLowerCase(Locale.ROOT);

        FileContentReader reader = fileReaderFactory.getReader(extension);

        List<Object[]> array = reader.read(file.get());

        fileStorageService.deleteFile(file.get());

        if (array == null || array.isEmpty()) {
            return new FileOperationResponse(
                    false,
                    "<tr><td>Archivo vacio</td><td>El archivo esta vacio</td></tr>",
                    null,
                    null
            );
        }

        FileOperationConfig operationConfig =
                fileOperationRegistry.get(pantalla);

        FileValidationConfig config = operationConfig.validation();

        Optional<FileOperationResponse> columnError = validateColumnCount(array, config);

        if (columnError.isPresent()) {
            return columnError.get();
        }

        Optional<FileOperationResponse> namesError =
                validateColumnNames(array, config);

        if (namesError.isPresent()) {
            return namesError.get();
        }

        // Validar tipos de datos e integridad de filas
        Optional<FileOperationResponse> dataError =
                validateDataTypes(array, config);

        if (dataError.isPresent()) {
            return dataError.get();
        }

// Validar registros duplicados
        Optional<FileOperationResponse> duplicateError =
                validateDuplicates(array, config);

        if (duplicateError.isPresent()) {
            return duplicateError.get();
        }

// Excluir encabezado.
        List<Object[]> records = array.subList(1, array.size());

// Delegar importación.
        FileImporter importer = fileImporterFactory.getImporter(pantalla);

        return importer.importFile(
                records,
                user,
                sociedad,
                divisionPersonal
        );        //return new UploadResponse(true, "Validación correcta.");
    }

    private Optional<FileOperationResponse> validateColumnCount(
            List<Object[]> array,
            FileValidationConfig config) {

        int usedColumns = array.get(0).length;
        int expectedCount = config.columns().size();

        if (usedColumns != expectedCount) {

            String expectedColumnNames = config.columns().stream()
                    .map(ColumnDefinition::name)
                    .collect(Collectors.joining(", "));

            String error = "<tr><td>Cantidad incorrecta de columnas</td><td>El archivo contiene "
                    + usedColumns + " columnas, por favor corrija a "
                    + expectedCount + " columnas: <b>"
                    + expectedColumnNames
                    + "</b>, y vuelva a intentar la carga.</td></tr>";

            return Optional.of(validationError(error));
        }

        return Optional.empty();
    }

    private Optional<FileOperationResponse> validateColumnNames(
            List<Object[]> array,
            FileValidationConfig config) {

        List<ColumnDefinition> expectedColumns = config.columns();

        String expectedColumnNames = expectedColumns.stream()
                .map(ColumnDefinition::name)
                .collect(Collectors.joining(", "));

        Object[] realColumns = array.get(0);

        for (int col = 0; col < realColumns.length; col++) {

            String realColumn = normalizeColumnName(
                    Objects.toString(realColumns[col], "")
            );

            String expectedColumn = normalizeColumnName(
                    expectedColumns.get(col).name()
            );

            if (!realColumn.equals(expectedColumn)) {

                String error = "<tr><td>Nombres de columnas incorrectos</td>"
                        + "<td>El archivo no contiene los nombres de columnas correctos, "
                        + "por favor corrija a los titulos esperados: <b>"
                        + expectedColumnNames
                        + "</b>, y vuelva a intentar la carga.</td></tr>";

                return Optional.of(validationError(error));
            }
        }

        return Optional.empty();
    }

    private String normalizeColumnName(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    private FileOperationResponse validationError(String errors) {
        return new FileOperationResponse(false, "<table>" + errors + "</table>",null,null);
    }

    private Optional<FileOperationResponse> validateDataTypes(
            List<Object[]> array,
            FileValidationConfig config) {

        // Errores separados por categoría
        List<String> typeErrors = new ArrayList<>();
        List<String> emptyColumnErrors = new ArrayList<>();

        // Contadores totales
        int typeErrorCount = 0;
        int emptyColumnErrorCount = 0;

        boolean containsInfo = false;

        for (int row = 1; row < array.size(); row++) {

            Object[] rowData = array.get(row);

            boolean doesRowHaveAnyData = false;
            List<String> emptyColumns = new ArrayList<>();

            for (int col = 0; col < config.columns().size(); col++) {

                Object cellValue = rowData[col];
                ColumnDefinition column = config.columns().get(col);

                String value = cellValue == null ? "" : cellValue.toString();
                boolean isEmpty = value.isBlank();

                // Validar celdas vacías y nulabilidad
                if (isEmpty) {
                    if (!column.nullable()) {
                        emptyColumns.add(column.name());
                    }
                    continue;
                }

                doesRowHaveAnyData = true;

                // Validar tipo de dato
                boolean valid = switch (column.type()) {
                    case STRING -> value.length() <= 100;
                    case DATE, DATETIME ->
                            isValidDate(value, column.acceptedDateFormats());
                    case INTEGER -> isValidInteger(value);
                    case DECIMAL -> isValidDecimal(value);
                    case ALPHABETIC -> isAlphabetic(value);
                };

                if (!valid) {
                    typeErrorCount++;

                    // Almacenar únicamente los primeros 50
                    if (typeErrorCount <= MAX_ERRORS) {
                        typeErrors.add(buildTypeError(row + 1, column));
                    }
                }
            }

            // Validar integridad de la fila
            if (doesRowHaveAnyData && !emptyColumns.isEmpty()) {

                emptyColumnErrorCount++;

                // Almacenar únicamente los primeros 50
                if (emptyColumnErrorCount <= MAX_ERRORS) {
                    emptyColumnErrors.add(
                            buildEmptyColumnsError(row + 1, emptyColumns)
                    );
                }
            }

            if (doesRowHaveAnyData) {
                containsInfo = true;
            }
        }

        // Construir respuesta de errores
        List<String> errors = new ArrayList<>();

        errors.addAll(buildErrorResponse(
                typeErrors,
                typeErrorCount,
                "Error tipo de dato",
                "errores de tipo de dato"
        ));

        errors.addAll(buildErrorResponse(
                emptyColumnErrors,
                emptyColumnErrorCount,
                "Columnas obligatorias vacías",
                "filas con celdas vacías en columnas obligatorias"
        ));

        if (!errors.isEmpty()) {
            return Optional.of(
                    validationError(String.join("", errors))
            );
        }

        if (!containsInfo) {
            return Optional.of(validationError(
                    "<tr><td>Archivo vacío</td><td>El archivo no contiene información.</td></tr>"
            ));
        }

        return Optional.empty();
    }

    private Optional<FileOperationResponse> validateDuplicates(
            List<Object[]> array,
            FileValidationConfig config) {

        if (config.allowDuplicates()) {
            return Optional.empty();
        }

        Map<List<String>, Integer> firstOccurrences = new HashMap<>();
        Set<Integer> duplicateRows = new LinkedHashSet<>();

        int duplicateCount = 0;

        for (int row = 1; row < array.size(); row++) {

            Object[] rowData = array.get(row);

            List<String> values = new ArrayList<>();
            boolean hasData = false;

            for (int col = 0; col < config.columns().size(); col++) {

                Object cell = col < rowData.length
                        ? rowData[col]
                        : null;

                String value = Objects.toString(cell, "");

                if (value.isBlank()) {
                    value = "";
                } else {
                    hasData = true;
                }

                values.add(value);
            }

            // Ignorar filas completamente vacías.
            if (!hasData) {
                continue;
            }

            // La fila física del archivo: índice + 1.
            int currentRow = row + 1;

            Integer firstRow = firstOccurrences.putIfAbsent(
                    List.copyOf(values),
                    currentRow
            );

            if (firstRow != null) {

                duplicateCount++;

                // Almacenar únicamente los primeros 50 casos.
                if (duplicateCount <= MAX_ERRORS) {
                    duplicateRows.add(firstRow);
                    duplicateRows.add(currentRow);
                }
            }
        }

        if (duplicateCount == 0) {
            return Optional.empty();
        }

        String error;

        if (duplicateCount <= MAX_ERRORS) {

            error = "<tr><td>Registros duplicados</td>"
                    + "<td>Se encontraron registros duplicados en las filas: "
                    + duplicateRows.stream()
                    .map(String::valueOf)
                    .collect(Collectors.joining(", "))
                    + ".</td></tr>";

        } else {

            error = "<tr><td>Registros duplicados</td>"
                    + "<td>Se encontraron " + duplicateCount
                    + " registros duplicados.</td></tr>";
        }

        return Optional.of(validationError(error));
    }

    private List<String> buildErrorResponse(
            List<String> categoryErrors,
            int totalErrors,
            String title,
            String description) {

        if (totalErrors == 0) {
            return List.of();
        }

        // Hasta 50: mostrar todos los errores individuales
        if (totalErrors <= MAX_ERRORS) {
            return categoryErrors;
        }

        // Más de 50: mostrar únicamente el resumen
        String error = "<tr><td>" + title + "</td>"
                + "<td>Se encontraron " + totalErrors
                + " " + description + ".</td></tr>";

        return List.of(error);
    }

    private String buildTypeError(int row, ColumnDefinition column) {

        String message = switch (column.type()) {
            case STRING ->
                    "El valor en la columna <strong>" + column.name()
                            + "</strong> no debe superar los 100 caracteres.";

            case DATE, DATETIME ->
                    "El valor en la columna <strong>" + column.name()
                            + "</strong> no es una fecha válida.";

            case INTEGER ->
                    "El valor en la columna <strong>" + column.name()
                            + "</strong> no es un número entero válido.";

            case DECIMAL ->
                    "El valor en la columna <strong>" + column.name()
                            + "</strong> no es un número decimal válido.";

            case ALPHABETIC ->
                    "El valor en la columna <strong>" + column.name()
                            + "</strong> debe contener solo letras.";
        };

        return "<tr><td>Formato incorrecto en Fila #" + row
                + "</td><td>" + message + "</td></tr>";
    }

    private String buildEmptyColumnsError(
            int row,
            List<String> emptyColumns) {

        String message = "La fila contiene celda(s) vacía(s): "
                + String.join(", ", emptyColumns);

        return "<tr><td>Datos incompletos en Fila #" + row
                + "</td><td>" + message + "</td></tr>";
    }

    private boolean isValidDate(String value, List<String> formats) {

        for (String format : formats) {
            try {
                String javaFormat = format.replace("yyyy", "uuuu");

                DateTimeFormatter formatter =
                        DateTimeFormatter.ofPattern(javaFormat, Locale.US)
                                .withResolverStyle(ResolverStyle.STRICT);

                LocalDate.parse(value, formatter);
                return true;

            } catch (DateTimeParseException ignored) {
            }
        }

        return false;
    }

    private boolean isValidInteger(String value) {
        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private boolean isValidDecimal(String value) {
        try {
            new BigDecimal(value.replace("$", ""));
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private boolean isAlphabetic(String value) {
        return value.matches("^[A-Za-z+]+$");
    }
}
