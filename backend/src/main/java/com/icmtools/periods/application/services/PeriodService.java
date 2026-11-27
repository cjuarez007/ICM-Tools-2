package com.icmtools.periods.application.services;

import com.icmtools.integrations.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.application.mappers.IcmQueryMapper;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import com.icmtools.periods.application.dto.PeriodsDto;

import org.springframework.stereotype.Service;

@Service
public class PeriodService {

    private final RestIcmClient icmClient;

    public PeriodService(RestIcmClient icmClient) {
        this.icmClient = icmClient;
    }

    public PeriodsDto getPeriods(String model) {

        var request = new IcmQueryRequestDto(
                "SELECT \"IDPeriodString\", \"StartDate\", \"EndDate\" FROM \"CfgDateStringPeriods\"",
                0,
                1
        );

        var response = icmClient.query(request, model);

        return IcmQueryMapper.mapResponse(
                        response,
                        PeriodsDto.class
                ).stream()
                .findFirst()
                .orElse(null);
    }
}