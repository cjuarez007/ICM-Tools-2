package com.icmtools.bonostransporte.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BonosTransporteRechazarRegistroRequest(
        @JsonProperty("Detalle") Long detalle,
        @JsonProperty("Comentarios") String comentarios) {
}
