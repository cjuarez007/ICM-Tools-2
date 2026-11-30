package com.icmtools.files.application.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public record ValidateFileRequest(
        @JsonAlias({"FileType", "file_type"}) String fileType,
        @JsonAlias({"Extension", "extension"}) String extension,
        @JsonAlias({"columns", "Columns"}) String[] columns,
        @JsonAlias({"types", "Types"}) String[] types,
        @JsonAlias({"nulleable_columns", "NulleableColumns", "nullableColumns"})
        String[] nulleableColumns,
        @JsonAlias({"LogPage", "log_page"}) String logPage,
        @JsonAlias({"LogType", "log_type"}) String logType,
        @JsonAlias({"LogBody", "log_body"}) String logBody,
        @JsonAlias({"AllowDuplicateEntries", "allow_duplicate_entries"})
        boolean allowDuplicateEntries
) {}
