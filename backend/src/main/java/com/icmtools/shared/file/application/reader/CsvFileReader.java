
package com.icmtools.shared.file.application.reader;

import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class CsvFileReader implements FileContentReader {

    private static final char DELIMITER = ',';

    @Override
    public List<Object[]> read(Path file) throws IOException {

        List<List<String>> data = new ArrayList<>();
        int maxColumns = 0;

        try (BufferedReader reader = Files.newBufferedReader(
                file, detectCharset(file))) {

            String line;

            while ((line = reader.readLine()) != null) {

                if (line.isBlank()) {
                    continue;
                }

                List<String> columns = parseCsvLine(line);

                // Eliminar BOM del primer encabezado, si existe.
                if (data.isEmpty() && !columns.isEmpty()) {
                    columns.set(0, columns.get(0).replaceFirst("^\uFEFF", ""));
                }

                maxColumns = Math.max(maxColumns, columns.size());
                data.add(columns);
            }
        }

        if (data.isEmpty()) {
            return null;
        }

        List<Object[]> result = new ArrayList<>(data.size());

        for (List<String> row : data) {

            Object[] values = new Object[maxColumns];

            for (int i = 0; i < row.size(); i++) {
                values[i] = row.get(i).isEmpty() ? null : row.get(i);
            }

            result.add(values);
        }

        return result;
    }

    private Charset detectCharset(Path file) throws IOException {

        byte[] content = Files.readAllBytes(file);

        if (content.length >= 2) {
            if (content[0] == (byte) 0xFF && content[1] == (byte) 0xFE) {
                return StandardCharsets.UTF_16LE;
            }

            if (content[0] == (byte) 0xFE && content[1] == (byte) 0xFF) {
                return StandardCharsets.UTF_16BE;
            }
        }

        try {
            StandardCharsets.UTF_8.newDecoder()
                    .decode(java.nio.ByteBuffer.wrap(content));

            return StandardCharsets.UTF_8;

        } catch (java.nio.charset.CharacterCodingException exception) {
            return Charset.forName("windows-1252");
        }
    }

    private List<String> parseCsvLine(String line) {

        List<String> columns = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean insideQuotes = false;

        for (int i = 0; i < line.length(); i++) {

            char current = line.charAt(i);

            if (current == '"') {

                if (insideQuotes
                        && i + 1 < line.length()
                        && line.charAt(i + 1) == '"') {

                    value.append('"');
                    i++;

                } else {
                    insideQuotes = !insideQuotes;
                }

            } else if (current == DELIMITER && !insideQuotes) {

                columns.add(value.toString());
                value.setLength(0);

            } else {
                value.append(current);
            }
        }

        columns.add(value.toString());

        return columns;
    }
}
