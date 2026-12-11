package com.icmtools.mttventradaenfoque.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RegistroMttvEntradaEnfoque(
        @JsonProperty("IDStore") String tienda,
        @JsonProperty("Enfoque") String enfoque,
        @JsonProperty("BEGDA") String inicio,
        @JsonProperty("ENDDA") String fin) {}
