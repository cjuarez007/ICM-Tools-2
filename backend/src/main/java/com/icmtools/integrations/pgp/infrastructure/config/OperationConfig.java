package com.icmtools.integrations.pgp.infrastructure.config;


public record OperationConfig(
        String archivo,
        String consultaSql
) {}