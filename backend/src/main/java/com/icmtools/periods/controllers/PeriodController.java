package com.icmtools.periods.controllers;

import com.icmtools.integrations.infrastructure.config.IcmProperties;
import com.icmtools.periods.application.dto.PeriodsDto;
import com.icmtools.periods.application.services.PeriodService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/periods")
public class PeriodController {

    private final PeriodService periodService;
    private final IcmProperties icmProperties;

    public PeriodController(
            PeriodService periodService,
            IcmProperties icmProperties) {

        this.periodService = periodService;
        this.icmProperties = icmProperties;
    }

    @GetMapping
    public PeriodsDto getPeriods() {
        return periodService.getPeriods(icmProperties.femcoep());
    }
}