package com.icmtools.shared.file.infrastructure.config;

import java.util.List;

public record FileValidationConfig(
        List<ColumnDefinition> columns,
        boolean allowDuplicates
) {
    // Mantiene compatibilidad con configuraciones existentes.
    public FileValidationConfig(List<ColumnDefinition> columns) {
        this(columns, false);
    }
}