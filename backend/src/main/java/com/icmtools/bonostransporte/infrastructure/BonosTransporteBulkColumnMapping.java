package com.icmtools.bonostransporte.infrastructure;

public record BonosTransporteBulkColumnMapping(
        String excelColumn,
        String postgreSQLColumn,
        int dataType,
        Object fixedValue,
        Integer excelColumnIndex) {

    public BonosTransporteBulkColumnMapping(String excelColumn, String postgreSQLColumn, int dataType, Object fixedValue) {
        this(excelColumn, postgreSQLColumn, dataType, fixedValue, null);
    }

    public BonosTransporteBulkColumnMapping(String excelColumn, String postgreSQLColumn, int dataType) {
        this(excelColumn, postgreSQLColumn, dataType, null, null);
    }

    public BonosTransporteBulkColumnMapping(String excelColumn, String postgreSQLColumn, int dataType, int excelColumnIndex) {
        this(excelColumn, postgreSQLColumn, dataType, null, excelColumnIndex);
    }

    public BonosTransporteBulkColumnMapping(String postgreSQLColumn, int dataType, Object fixedValue) {
        this(null, postgreSQLColumn, dataType, fixedValue, null);
    }
}
