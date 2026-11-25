package com.icmtools.backend.api;

import com.fasterxml.jackson.annotation.JsonAlias;

public class ValidateFileRequest {

    @JsonAlias({"FileType", "file_type"})
    private String fileType;

    @JsonAlias({"Extension", "extension"})
    private String extension;

    @JsonAlias({"columns", "Columns"})
    private String[] columns;

    @JsonAlias({"types", "Types"})
    private String[] types;

    @JsonAlias({"nulleable_columns", "NulleableColumns", "nullableColumns"})
    private String[] nulleableColumns;

    @JsonAlias({"LogPage", "log_page"})
    private String logPage;

    @JsonAlias({"LogType", "log_type"})
    private String logType;

    @JsonAlias({"LogBody", "log_body"})
    private String logBody;

    @JsonAlias({"AllowDuplicateEntries", "allow_duplicate_entries"})
    private boolean allowDuplicateEntries;

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public String getExtension() {
        return extension;
    }

    public void setExtension(String extension) {
        this.extension = extension;
    }

    public String[] getColumns() {
        return columns;
    }

    public void setColumns(String[] columns) {
        this.columns = columns;
    }

    public String[] getTypes() {
        return types;
    }

    public void setTypes(String[] types) {
        this.types = types;
    }

    public String[] getNulleableColumns() {
        return nulleableColumns;
    }

    public void setNulleableColumns(String[] nulleableColumns) {
        this.nulleableColumns = nulleableColumns;
    }

    public String getLogPage() {
        return logPage;
    }

    public void setLogPage(String logPage) {
        this.logPage = logPage;
    }

    public String getLogType() {
        return logType;
    }

    public void setLogType(String logType) {
        this.logType = logType;
    }

    public String getLogBody() {
        return logBody;
    }

    public void setLogBody(String logBody) {
        this.logBody = logBody;
    }

    public boolean isAllowDuplicateEntries() {
        return allowDuplicateEntries;
    }

    public void setAllowDuplicateEntries(boolean allowDuplicateEntries) {
        this.allowDuplicateEntries = allowDuplicateEntries;
    }
}