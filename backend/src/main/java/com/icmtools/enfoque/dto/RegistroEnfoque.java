package com.icmtools.enfoque.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RegistroEnfoque(
        @JsonProperty("IDStore") String idStore,
        @JsonProperty("Date") String date,
        @JsonProperty("Value") String value) {}
