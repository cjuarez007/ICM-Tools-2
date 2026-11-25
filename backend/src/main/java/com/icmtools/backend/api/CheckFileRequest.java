package com.icmtools.backend.api;

import com.fasterxml.jackson.annotation.JsonAlias;

public class CheckFileRequest {

    @JsonAlias({"FileType", "file_type"})
    private String fileType;

    @JsonAlias({"Extension", "extension"})
    private String extension;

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
}