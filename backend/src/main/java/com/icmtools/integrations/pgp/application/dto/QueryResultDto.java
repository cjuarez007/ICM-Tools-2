package com.icmtools.integrations.pgp.application.dto;

import java.util.List;

public record QueryResultDto(
        List<String> headers,
        List<List<String>> rows
) {
    public int getRecordCount() {
        return rows.size();
    }
}