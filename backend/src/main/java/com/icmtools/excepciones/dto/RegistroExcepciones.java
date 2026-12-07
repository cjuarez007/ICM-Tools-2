package com.icmtools.excepciones.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RegistroExcepciones(
        @JsonProperty("Empleado") String empleado,
        @JsonProperty("Fecha") String fecha,
        @JsonProperty("CCNom") String ccnom,
        @JsonProperty("Monto") float monto,
        @JsonProperty("Motivo") String motivo) {}
