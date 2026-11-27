package com.icmtools.divisiones.application.dto;

import java.util.List;

/** Respuesta con la misma forma que el legado: { "l": [...] }. */
public record PersonnelDivisionsResponseDto(
        List<PersonnelDivisionDto> l
) {}
