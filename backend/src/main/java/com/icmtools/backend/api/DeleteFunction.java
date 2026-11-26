package com.icmtools.backend.api;

import com.fasterxml.jackson.annotation.JsonAlias;

public class DeleteFunction {

    @JsonAlias({"FilePath", "file_path"})
    private String filePath;

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }
}