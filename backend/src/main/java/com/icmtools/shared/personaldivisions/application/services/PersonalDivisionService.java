package com.icmtools.shared.personaldivisions.application.services;

import com.icmtools.integrations.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.application.mappers.IcmQueryMapper;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import com.icmtools.payees.application.services.PayeeService;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PersonalDivisionService {

    private final RestIcmClient icmClient;
    private final PayeeService payeeService;

    public PersonalDivisionService(RestIcmClient icmClient, PayeeService payeeService) {
        this.icmClient = icmClient;
        this.payeeService = payeeService;
    }

    public List<PersonalDivisionDto> getPersonnelDExternalTables(
            String email,
            String model,
            String society) {

        var payeeId = payeeService.getPayeeByUserEmail(email, model);

        if (payeeId.isEmpty()) {
            return List.of();
        }

        String normalizedPayeeId = payeeId.get()
                .replace("'", "''");
        String normalizedSociety = society.replace("'", "''");

        String query = """
                SELECT DISTINCT
                    P."IDPersonalDivision" AS "PersonalDivision",
                    CONCAT('(', P."IDPersonalDivision", ') ', P."Description") AS "Description"
                FROM "CfgWebPermissionLevel" C
                INNER JOIN "CatPersonalDivision" P
                    ON C."Level1" = P."IDSociety"
                    AND C."Level2" = P."IDPersonalDivision"
                WHERE C."Level1" = '%s'
                    AND C."PayeeID" = '%s'

                UNION

                SELECT DISTINCT
                    D."IDPersonalDivision" AS "PersonalDivision",
                    CONCAT('(', D."IDPersonalDivision", ') ', D."Description") AS "Description"
                FROM "CfgWebPermission" W
                INNER JOIN "CatSociety" S
                    ON W."IDSociety" = S."IDSociety"
                INNER JOIN "CatPersonalDivision" D
                    ON W."IDPersonalDivision" = D."IDPersonalDivision"
                WHERE W."IDSociety" = '%s'
                    AND W."PayeeID" = '%s'
                ORDER BY 1
                """.formatted(
                normalizedSociety,
                normalizedPayeeId,
                normalizedSociety,
                normalizedPayeeId
        );

        var request = new IcmQueryRequestDto(
                query,
                0,
                1000
        );

        var response = icmClient.query(request, model);

        return IcmQueryMapper.mapResponse(
                response,
                PersonalDivisionDto.class
        );
    }
}