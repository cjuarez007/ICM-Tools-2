package com.icmtools.mttventradaventas.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Registro equivalente a la entidad Registro del controlador legado. */
public record Registro(
        @JsonProperty("IDPLAZA") String idPlaza,
        @JsonProperty("CRTIENDA") String crTienda,
        @JsonProperty("FECHA") String fecha,
        @JsonProperty("TRAFICO") BigDecimal trafico,
        @JsonProperty("VTACONTABLE") BigDecimal ventaContable) {
}
