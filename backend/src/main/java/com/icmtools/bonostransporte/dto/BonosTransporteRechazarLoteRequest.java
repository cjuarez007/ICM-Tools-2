package com.icmtools.bonostransporte.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BonosTransporteRechazarLoteRequest(
        @JsonProperty("LoteId") Long loteId,
        @JsonProperty("Periodo") String periodo,
        @JsonProperty("Comentarios") String comentarios) {
}
