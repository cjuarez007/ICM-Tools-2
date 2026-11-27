package com.icmtools.files.application.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public record CheckFileRequest(
        @JsonAlias({"FileType", "file_type"}) String fileType,
        @JsonAlias({"Extension", "extension"}) String extension
) {}
