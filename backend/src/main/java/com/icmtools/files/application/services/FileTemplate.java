package com.icmtools.files.application.services;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public class FileTemplate {
    public enum Access { SHARED, SESSION, MANAGED }

    final String module;
    final Access access;

    public FileTemplate(String module, Access access) {
        this.module = module;
        this.access = access;
    }

    public boolean ignoreTrailingEmptyColumns() {
        return false;
    }

    public boolean validateCells() {
        return true;
    }

    /** Null preserves the cell's displayed Excel format. */
    public DateTimeFormatter excelDateFormat(int column, short excelFormat) {
        return null;
    }

    public String dateError(String column, String value) {
        for (String pattern : new String[]{"dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "yyyy/MM/dd"}) {
            try {
                LocalDate.parse(value, DateTimeFormatter.ofPattern(pattern, Locale.ROOT));
                return null;
            } catch (DateTimeParseException ignored) {
                // Try the next supported format.
            }
        }
        return "no es una fecha válida";
    }
}
