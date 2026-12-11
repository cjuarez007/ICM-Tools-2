package com.icmtools.integrations.icm.application.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record IcmEmailRequestDto(
        List<String> to,
        List<String> cc,
        List<String> bcc,
        String subject,
        String body,
        List<IcmEmailAttachmentDto> attachments,

        @JsonProperty("use_html")
        boolean useHtml
) {}