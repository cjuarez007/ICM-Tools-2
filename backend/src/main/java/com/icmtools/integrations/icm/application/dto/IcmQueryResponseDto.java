package com.icmtools.integrations.icm.application.dto;

import java.util.List;

public record IcmQueryResponseDto(
        List<IcmColumnDefinitionDto> columnDefinitions,
        List<List<Object>> data
) {}