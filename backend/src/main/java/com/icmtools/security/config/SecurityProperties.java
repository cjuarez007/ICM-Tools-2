package com.icmtools.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "icmtools.security")
public record SecurityProperties(
        Maintenance maintenance
) {
    public record Maintenance(
            boolean enabled
    ) {}
}