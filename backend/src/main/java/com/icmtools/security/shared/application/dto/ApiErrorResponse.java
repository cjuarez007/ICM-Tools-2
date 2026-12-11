package com.icmtools.security.shared.application.dto;

import com.icmtools.security.shared.domain.enums.MessageType;

public record ApiErrorResponse(
        String code,
        String title,
        String primaryMessage,
        String secondaryMessage,
        MessageType type
) {
}