package com.icmtools.integrations.icm.application.dto;

public record IcmColumnDefinitionDto(
        String name,
        String type,
        Boolean nullable
) {}