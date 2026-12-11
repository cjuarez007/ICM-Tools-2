package com.icmtools.shared.file.application.reader;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

@Component
public class FileReaderFactory {

    private final Map<String, FileContentReader> readers;

    public FileReaderFactory(
            CsvFileReader csvFileReader,
            ExcelFileReader excelFileReader) {

        this.readers = Map.of(
                ".csv", csvFileReader,
                ".xlsx", excelFileReader
        );
    }

    public FileContentReader getReader(String extension) {

        FileContentReader reader = readers.get(
                extension.toLowerCase(Locale.ROOT)
        );

        if (reader == null) {
            throw new IllegalArgumentException(
                    "Formato de archivo no soportado: " + extension
            );
        }

        return reader;
    }
}