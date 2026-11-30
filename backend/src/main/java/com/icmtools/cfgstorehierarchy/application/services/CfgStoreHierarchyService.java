package com.icmtools.cfgstorehierarchy.application.services;

import com.icmtools.cfgstorehierarchy.application.dto.CfgStoreHierarchyDto;
import com.icmtools.integrations.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.application.mappers.IcmQueryMapper;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CfgStoreHierarchyService {

    private final RestIcmClient icmClient;

    public CfgStoreHierarchyService(RestIcmClient icmClient) {
        this.icmClient = icmClient;
    }

    public List<CfgStoreHierarchyDto> getCfgStoreHierarchy(String model) {

        var request = new IcmQueryRequestDto(
                """
                SELECT
                    "IDStore",
                    "IDZone",
                    "IDSociety",
                    "IDPersonalDivision"
                FROM "CfgStoreHierarchy"
                """,
                0,
                0
        );

        var response = icmClient.query(request, model);

        return IcmQueryMapper.mapResponse(
                response,
                CfgStoreHierarchyDto.class
        );
    }
}