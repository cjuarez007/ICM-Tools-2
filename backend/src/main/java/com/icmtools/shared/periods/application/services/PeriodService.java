package com.icmtools.shared.periods.application.services;

import com.icmtools.integrations.icm.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.icm.application.mappers.IcmQueryMapper;
import com.icmtools.integrations.icm.infrastructure.clients.RestIcmClient;
import com.icmtools.shared.periods.application.dto.PeriodDto;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class PeriodService {

    private final RestIcmClient icmClient;

    public PeriodService(RestIcmClient icmClient) {
        this.icmClient = icmClient;
    }

    /**
     * Obtiene la lista de periodos combinando los periodos externos y los
     * periodos asociados a nómina crítica.
     *
     * Primero consulta los periodos externos aplicando el filtro indicado
     * mediante el parámetro limit. Posteriormente, obtiene los periodos
     * registrados en NominaCriticaICMT.
     *
     * Ambos resultados se combinan en una sola lista de periodos.
     *
     * @param limit Filtro temporal para consultar los periodos externos:
     *              0 = año actual y anterior.
     *              1 = mes anterior, actual y siguiente.
     *              2 = últimas tres semanas completas anteriores.
     * @param model Modelo de ICM utilizado para realizar las consultas.
     * @return Lista de periodos externos y de nómina crítica.
     */
    public List<PeriodDto> getPeriods(int limit, String model) {

        List<PeriodDto> periods = new ArrayList<>();

        periods.addAll(getExternalPeriods(limit, model));
        periods.addAll(getNominaCritica(model));

        return periods.stream()
                .collect(Collectors.toMap(
                        PeriodDto::periodId,
                        period -> period,
                        (existing, replacement) -> existing,
                        LinkedHashMap::new
                ))
                .values()
                .stream()
                .toList();
    }

    /**
     * Obtiene los periodos externos de ICM según el filtro temporal indicado.
     *
     * Consulta CfgDateStringPeriod y relaciona sus registros con la tabla
     * Time_ para obtener únicamente los periodos correspondientes al nivel
     * Weeks y al identificador temporal T001.
     *
     * El parámetro limit determina el rango temporal de los periodos:
     * año actual y anterior, meses cercanos o últimas tres semanas completas.
     *
     * @param limit Filtro temporal (0, 1 o 2).
     * @param model Modelo de ICM utilizado para realizar la consulta.
     */
    public List<PeriodDto> getExternalPeriods(int limit, String model) {

        if (limit < 0 || limit > 2) {
            throw new IllegalArgumentException(
                    "El parámetro limit debe ser 0, 1 o 2."
            );
        }

        String query = """
                SELECT DISTINCT
                    C."IDPeriod" AS "PeriodId",
                    CONCAT(
                        '(',
                        C."PeriodName",
                        ') #',
                        LEFT(C."PeriodNumber"::TEXT, 1),
                        ' de ',
                        SUBSTRING(
                            'Ene Feb Mar Abr May Jun Jul Ago Sep Oct Nov Dic',
                            (C."Month"::integer * 4) - 3,
                            3
                        ),
                        ' ',
                        C."DateStart"::TEXT,
                        ' - ',
                        C."DateEnd"::TEXT
                    ) AS "PeriodName"
                FROM "CfgDateStringPeriod" C
                INNER JOIN "Time_" T
                    ON C."PeriodName" = T."Name_"
                WHERE T."TimeID_" = 'T001'
                  AND T."Level_" = 'Weeks'
                  AND (
                        (
                            %d = 0
                            AND CAST(C."Year" AS integer) IN (
                                EXTRACT(YEAR FROM NOW()) - 1,
                                EXTRACT(YEAR FROM NOW())
                            )
                        )
                        OR (
                            %d = 1
                            AND EXTRACT(MONTH FROM NOW()) > 1
                            AND CAST(C."Year" AS integer) = EXTRACT(YEAR FROM NOW())
                            AND C."Month"::integer IN (
                                EXTRACT(MONTH FROM NOW()) - 1,
                                EXTRACT(MONTH FROM NOW()),
                                EXTRACT(MONTH FROM NOW()) + 1
                            )
                        )
                        OR (
                            %d = 1
                            AND EXTRACT(MONTH FROM NOW()) = 1
                            AND (
                                (
                                    CAST(C."Year" AS integer) = EXTRACT(YEAR FROM NOW()) - 1
                                    AND C."Month"::integer = 12
                                )
                                OR (
                                    CAST(C."Year" AS integer) = EXTRACT(YEAR FROM NOW())
                                    AND C."Month"::integer IN (
                                        EXTRACT(MONTH FROM NOW()),
                                        EXTRACT(MONTH FROM NOW()) + 1
                                    )
                                )
                            )
                        )
                        OR (
                            %d = 2
                            AND C."DateStart" IN (
                                DATE_TRUNC('week', NOW()) - INTERVAL '7 days',
                                DATE_TRUNC('week', NOW()) - INTERVAL '14 days',
                                DATE_TRUNC('week', NOW()) - INTERVAL '21 days'
                            )
                        )
                  )
                """.formatted(limit, limit, limit, limit);

        var request = new IcmQueryRequestDto(
                query,
                0,
                1000
        );

        var response = icmClient.query(request, model);

        return IcmQueryMapper.mapResponse(
                response,
                PeriodDto.class
        );
    }
    /**
     * Obtiene los periodos asociados a registros de nómina crítica.
     *
     * Consulta NominaCriticaICMT y la relaciona con CfgDateStringPeriod
     * mediante el identificador del periodo (PeriodId / IDPeriod).
     *
     * Devuelve únicamente los periodos que tienen correspondencia entre
     * ambas tablas, utilizando DISTINCT para evitar duplicados dentro
     * del resultado de esta consulta.
     *
     * @param model Modelo de ICM utilizado para realizar la consulta.
     */
    private List<PeriodDto> getNominaCritica(String model) {

        String query = """
            SELECT DISTINCT
                N."PeriodId" AS "PeriodId",
                CONCAT(
                    '(',
                    C."PeriodName",
                    ') #',
                    LEFT(C."PeriodNumber"::TEXT, 1),
                    ' de ',
                    SUBSTRING(
                        'Ene Feb Mar Abr May Jun Jul Ago Sep Oct Nov Dic',
                        (C."Month"::integer * 4) - 3,
                        3
                    ),
                    ' ',
                    C."DateStart"::TEXT,
                    ' - ',
                    C."DateEnd"::TEXT
                ) AS "PeriodName"
            FROM "NominaCriticaICMT" N
            INNER JOIN "CfgDateStringPeriod" C
                ON C."IDPeriod" = N."PeriodId"
            """;

        var request = new IcmQueryRequestDto(query, 0, 1000);

        var response = icmClient.query(request, model);

        return IcmQueryMapper.mapResponse(
                response,
                PeriodDto.class
        );
    }
}