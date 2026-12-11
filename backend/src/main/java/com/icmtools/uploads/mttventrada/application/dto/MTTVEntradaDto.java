package com.icmtools.uploads.mttventrada.application.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MTTVEntradaDto(
        @JsonProperty("CASOTABULADOR")
        String casoTabulador,

        @JsonProperty("PLAZA_A")
        String plazaA,

        @JsonProperty("CRTIENDA_A")
        String crtiendaA,

        @JsonProperty("PLAZA_B")
        String plazaB,

        @JsonProperty("CRTIENDA_B")
        String crtiendaB,

        @JsonProperty("BEGDA")
        String begda,

        @JsonProperty("ENDDA")
        String endda,

        @JsonProperty("LGART")
        String lgart
) {}