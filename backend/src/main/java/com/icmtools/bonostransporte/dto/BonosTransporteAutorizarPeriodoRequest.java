package com.icmtools.bonostransporte.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BonosTransporteAutorizarPeriodoRequest(
        @JsonProperty("Periodo") String periodo,
        @JsonProperty("Comentarios") String comentarios) {
}
