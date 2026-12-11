package com.icmtools.security.application.dto;

public record SessionStartRequest(
        String model,
        String user,
        String key
) {}