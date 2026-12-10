package com.icmtools.bonostransporte.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class BonosTransporteInsertDataRequest {
    private String society;
    private String personnelDivision;
    private String period;
    private String fileType;
    private String extension;

    @JsonProperty("Society")
    public String getSociety() {
        return society;
    }

    @JsonProperty("Society")
    public void setSociety(String society) {
        this.society = society;
    }

    @JsonProperty("PersonnelDivision")
    public String getPersonnelDivision() {
        return personnelDivision;
    }

    @JsonProperty("PersonnelDivision")
    public void setPersonnelDivision(String personnelDivision) {
        this.personnelDivision = personnelDivision;
    }

    @JsonProperty("Period")
    public String getPeriod() {
        return period;
    }

    @JsonProperty("Period")
    public void setPeriod(String period) {
        this.period = period;
    }

    @JsonProperty("FileType")
    public String getFileType() {
        return fileType;
    }

    @JsonProperty("FileType")
    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    @JsonProperty("Extension")
    public String getExtension() {
        return extension;
    }

    @JsonProperty("Extension")
    public void setExtension(String extension) {
        this.extension = extension;
    }
}
