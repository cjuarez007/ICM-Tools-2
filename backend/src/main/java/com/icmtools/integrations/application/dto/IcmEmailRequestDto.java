package com.icmtools.integrations.application.dto;

import java.util.List;

public record IcmEmailRequestDto(
        List<String> to,
        List<String> cc,
        String subject,
        String body,
        List<Attachment> attachments,
        boolean useHtml
) {
    public record Attachment(String fileName, String content) {}
}