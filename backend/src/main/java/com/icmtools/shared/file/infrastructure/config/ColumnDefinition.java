package com.icmtools.shared.file.infrastructure.config;

import java.util.List;

public record ColumnDefinition(
        String name,
        ColumnType type,
        boolean nullable,
        boolean required,
        List<String> acceptedDateFormats
) {}