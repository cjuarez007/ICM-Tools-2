package com.icmtools.integrations.icm.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class IcmConfig {

    @Bean
    public RestClient icmRestClient(
            RestClient.Builder builder,
            IcmProperties properties) {

        return builder
                .baseUrl(properties.baseUrl())
                .build();
    }
}