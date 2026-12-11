package com.icmtools.uploads.mttventrada.application.dto;

import java.time.LocalDate;
//representa mi salida de postgrecon el sresult.
public record MTTVEntradaResultDto(
        Integer casoTabulador,
        String crplazaA,
        String crtiendaA,
        String tdaA,
        String crplazaB,
        String crtiendaB,
        String tdaB,
        LocalDate begda,
        LocalDate endda,
        String lgart,
        Integer ids,
        String deserror,
        LocalDate dateInsert
) {}