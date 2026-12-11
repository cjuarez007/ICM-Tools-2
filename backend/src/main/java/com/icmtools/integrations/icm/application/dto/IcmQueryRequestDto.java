package com.icmtools.integrations.icm.application.dto;

public record IcmQueryRequestDto(
        String queryString,
        int offset,
        int limit
) {}