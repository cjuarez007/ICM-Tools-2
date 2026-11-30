package com.icmtools.sociedades.application.services;

import com.icmtools.integrations.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.application.mappers.IcmQueryMapper;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import com.icmtools.payees.application.services.PayeeService;
import com.icmtools.sociedades.application.dto.SociedadDto;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class SociedadService {

    private final RestIcmClient icmClient;
    private final PayeeService payeeService;

    public SociedadService(
            RestIcmClient icmClient,
            PayeeService payeeService) {

        this.icmClient = icmClient;
        this.payeeService = payeeService;
    }

    public List<SociedadDto> getSocietiesExternalTables(
            String email,
            String model) {

        var payeeId = payeeService.getPayeeByUserEmail(email, model);

        if (payeeId.isEmpty()) {
            return List.of();
        }

        String normalizedPayeeId = payeeId.get()
                .replace("'", "''");

        var request = new IcmQueryRequestDto(
                """
                SELECT DISTINCT
                    J."IDSociety" AS "IDSociety",
                    CONCAT('(', J."IDSociety", ') ', D."Description") AS "Description"
                FROM "CfgWebPermission" C
                INNER JOIN "CfgStoreHierarchy" J
                    ON C."IDPersonalDivision" = J."IDPersonalDivision"
                INNER JOIN "CatSociety" D
                    ON J."IDSociety" = D."IDSociety"
                WHERE C."PayeeID" = '%s'

                UNION

                SELECT DISTINCT
                    C."Level1" AS "IDSociety",
                    CONCAT('(', C."Level1", ') ', S."Description") AS "Description"
                FROM "CfgWebPermissionLevel" C
                INNER JOIN "CatSociety" S
                    ON C."Level1" = S."IDSociety"
                WHERE C."PayeeID" = '%s'

                ORDER BY 1
                """.formatted(normalizedPayeeId, normalizedPayeeId),
                0,
                1000
        );

        var response = icmClient.query(request, model);

        return IcmQueryMapper.mapResponse(
                response,
                SociedadDto.class
        );
    }
}