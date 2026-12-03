package com.icmtools.mttventradaenfoque.services;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.integrations.application.services.IcmTableService;
import com.icmtools.mttventradaenfoque.dto.RegistroMttvEntradaEnfoque;

@Service
public class MttvEntradaEnfoqueService {
    private static final List<String> COLUMNAS = List.of("TDA", "ENFOQ", "BEGDA", "ENDDA");
    private static final List<DateTimeFormatter> FORMATOS = List.of(
            "dd/MM/uuuu", "uuuu/MM/dd", "uuuu-MM-dd", "dd-MM-uuuu").stream()
            .map(p -> DateTimeFormatter.ofPattern(p, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)).toList();
    private final IcmTableService icm;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public MttvEntradaEnfoqueService(IcmTableService icm, JdbcTemplate jdbc, ObjectMapper mapper) {
        this.icm = icm;
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public List<RegistroMttvEntradaEnfoque> leerRegistros(Object[][] filas) {
        if (filas == null || filas.length == 0 || filas[0].length != COLUMNAS.size()) {
            throw new IllegalArgumentException("Se requieren las columnas TDA, ENFOQ, BEGDA y ENDDA.");
        }
        for (int c = 0; c < COLUMNAS.size(); c++) {
            if (!COLUMNAS.get(c).equalsIgnoreCase(Objects.toString(filas[0][c], "").trim())) {
                throw new IllegalArgumentException("Se esperaba la columna " + COLUMNAS.get(c) + ".");
            }
        }
        var registros = new ArrayList<RegistroMttvEntradaEnfoque>();
        for (int i = 1; i < filas.length; i++) {
            var valores = Arrays.stream(filas[i]).map(v -> Objects.toString(v, "").trim()).toList();
            if (valores.stream().allMatch(String::isEmpty)) continue;
            if (valores.size() != COLUMNAS.size() || valores.contains("")) {
                throw new IllegalArgumentException("Datos incompletos en la fila " + (i + 1) + ".");
            }
            registros.add(new RegistroMttvEntradaEnfoque(valores.get(0), valores.get(1),
                    fecha(valores.get(2), i + 1, "BEGDA"), fecha(valores.get(3), i + 1, "ENDDA")));
        }
        return registros;
    }

    private String fecha(String valor, int fila, String columna) {
        for (var formato : FORMATOS) {
            try {
                return LocalDate.parse(valor, formato).atStartOfDay().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (DateTimeParseException ignored) {
                // Intentar el siguiente formato admitido.
            }
        }
        throw new IllegalArgumentException("Fecha inválida en " + columna + ", fila " + fila + ".");
    }

    public List<Map<String, Object>> registrar(List<RegistroMttvEntradaEnfoque> registros, String modelo)
            throws JsonProcessingException {
        String catalogo = icm.getTableAsJson("CatStore", List.of("IDStore"),
                "DEBUG".equalsIgnoreCase(modelo) ? "femcoepdev" : modelo);
        return jdbc.queryForList("SELECT * FROM public.z_mt_inc_variable_entrada_enfoque(?::json, ?::json)",
                mapper.writeValueAsString(registros), catalogo);
    }
}
