package com.icmtools.shared.file.infrastructure.config;

import java.util.Set;

public record FileOperationConfig(
        String directory,
        Set<String> extensions,
        FileValidationConfig validation
) {
    private static final Set<String> DEFAULT_EXTENSIONS =
            Set.of(".xlsx", ".csv");

    public FileOperationConfig(String directory) {
        this(directory, DEFAULT_EXTENSIONS, null);
    }

    public FileOperationConfig(
            String directory,
            FileValidationConfig validation
    ) {
        this(directory, DEFAULT_EXTENSIONS, validation);
    }
}