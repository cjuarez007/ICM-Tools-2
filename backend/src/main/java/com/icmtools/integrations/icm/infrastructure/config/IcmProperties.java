package com.icmtools.integrations.icm.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "icm")
public record IcmProperties(
        String baseUrl,
        String token,
        String femco,
        String femcovs,
        String femcoep
) {}