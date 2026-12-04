package com.icmtools.enfoque;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.Locale;

public final class FechaEnfoque {
    private static final DateTimeFormatter FORMATO = new DateTimeFormatterBuilder()
            .appendPattern("dd/MM/").appendValue(ChronoField.YEAR, 4)
            .toFormatter(Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);

    private FechaEnfoque() {}

    public static LocalDate parse(String valor) {
        return LocalDate.parse(valor, FORMATO);
    }

    public static String format(LocalDate fecha) {
        return fecha.format(FORMATO);
    }
}
