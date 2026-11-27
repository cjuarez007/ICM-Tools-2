package com.icmtools.integrations.application.dto;

public record IcmColumnDefinitionDto(
        String name,
        String type,
        Boolean nullable
) {}