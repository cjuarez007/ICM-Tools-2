package com.icmtools.enfoque;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.Locale;

public final class FechaEnfoque {
    public static final String FORMATOS_ADMITIDOS = "dd/MM/yyyy, dd-MM-yyyy o yyyy-MM-dd";
    private static final DateTimeFormatter FORMATO = new DateTimeFormatterBuilder()
            .appendPattern("dd/MM/").appendValue(ChronoField.YEAR, 4)
            .toFormatter(Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DIA_MES_ANIO = DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    private FechaEnfoque() {}

    public static LocalDate parse(String valor) {
        if (valor.length() == 10) {
            if (valor.charAt(4) == '-') {
                return LocalDate.parse(valor, DateTimeFormatter.ISO_LOCAL_DATE);
            }
            if (valor.charAt(2) == '-') {
                return LocalDate.parse(valor, DIA_MES_ANIO);
            }
        }
        return LocalDate.parse(valor, FORMATO);
    }

    public static String format(LocalDate fecha) {
        return fecha.format(FORMATO);
    }
}
