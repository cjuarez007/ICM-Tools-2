package com.icmtools.integrations.application.dto;

public record IcmQueryRequestDto(
        String queryString,
        int offset,
        int limit
) {}