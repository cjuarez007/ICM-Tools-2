package com.icmtools.shared.sociedades.application.services;

import com.icmtools.integrations.icm.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.icm.application.dto.IcmQueryResponseDto;
import com.icmtools.integrations.icm.application.mappers.IcmQueryMapper;
import com.icmtools.integrations.icm.infrastructure.clients.RestIcmClient;
import com.icmtools.shared.payees.application.services.PayeeService;
import com.icmtools.security.domain.entities.User;
import com.icmtools.shared.logs.application.services.LogService;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class SociedadService {

    private final RestIcmClient icmClient;
    private final PayeeService payeeService;
    private final LogService logService;
    private static final Logger log = LoggerFactory.getLogger(SociedadService.class);

    public SociedadService(
            RestIcmClient icmClient,
            PayeeService payeeService,
            LogService logService) {

        this.icmClient = icmClient;
        this.payeeService = payeeService;
        this.logService=logService;
    }

    public List<SociedadDto> getSocietiesExternalTables(User user) {

        String email = user.email().toLowerCase(Locale.ROOT);
        String model = user.model().toLowerCase(Locale.ROOT);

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

        IcmQueryResponseDto response;

        try {
            response = icmClient.query(request, model);
        } catch (RuntimeException ex) {

            String descripcionError="Error al consultar sociedades en ICM";
            logService.insertLog(
                    user,
                    "Sociedades",
                    "ERROR",
                    descripcionError + ex.getMessage(),
                    null
            );

            log.error(descripcionError, ex);

            throw ex;
        }

        return IcmQueryMapper.mapResponse(
                response,
                SociedadDto.class
        );
    }
}