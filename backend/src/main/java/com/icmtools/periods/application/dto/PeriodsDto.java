package com.icmtools.periods.application.dto;

import java.time.LocalDate;

public record PeriodsDto(
        String IDPeriodString,
        LocalDate StartDate,
        LocalDate EndDate
) {}