package com.icmtools.files.application.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public record DeleteFileRequest(
        @JsonAlias({"FilePath", "file_path", "filePath"}) String filePath
) {}
