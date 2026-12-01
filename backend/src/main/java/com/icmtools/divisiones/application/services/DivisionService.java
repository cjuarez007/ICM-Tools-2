package com.icmtools.divisiones.application.services;

import com.icmtools.divisiones.application.dto.PersonnelDivisionDto;
import com.icmtools.integrations.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.application.mappers.IcmQueryMapper;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import com.icmtools.payees.application.services.PayeeService;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DivisionService {

    private final RestIcmClient icmClient;
    private final PayeeService payeeService;

    public DivisionService(
            RestIcmClient icmClient,
            PayeeService payeeService) {

        this.icmClient = icmClient;
        this.payeeService = payeeService;
    }

    public List<PersonnelDivisionDto> getPersonnelDivisionsBySociety(
            String email,
            String model,
            String society) {

        var payeeId = payeeService.getPayeeByUserEmail(email, model);

        if (payeeId.isEmpty()) {
            return List.of();
        }

        String normalizedPayeeId = payeeId.get()
                .replace("'", "''");

        String normalizedSociety = society
                .replace("'", "''");

        var request = new IcmQueryRequestDto(
                """
                SELECT DISTINCT
                    P."IDPersonalDivision" AS "PersonnelDivisionValue",
                    CONCAT('(', P."IDPersonalDivision", ') ', P."Description") AS "PersonnelDivisionName"
                FROM "CfgWebPermissionLevel" C
                INNER JOIN "CatPersonalDivision" P
                    ON C."Level1" = P."IDSociety"
                    AND C."Level2" = P."IDPersonalDivision"
                WHERE C."Level1" = '%1$s'
                    AND C."PayeeID" = '%2$s'

                UNION

                SELECT DISTINCT
                    D."IDPersonalDivision" AS "PersonnelDivisionValue",
                    CONCAT('(', D."IDPersonalDivision", ') ', D."Description") AS "PersonnelDivisionName"
                FROM "CfgWebPermission" W
                INNER JOIN "CatSociety" S
                    ON W."IDSociety" = S."IDSociety"
                INNER JOIN "CatPersonalDivision" D
                    ON W."IDPersonalDivision" = D."IDPersonalDivision"
                WHERE W."IDSociety" = '%1$s'
                    AND W."PayeeID" = '%2$s'

                ORDER BY 1
                """.formatted(normalizedSociety, normalizedPayeeId),
                0,
                1000
        );

        var response = icmClient.query(request, model);

        return IcmQueryMapper.mapResponse(
                response,
                PersonnelDivisionDto.class
        );
    }
}
