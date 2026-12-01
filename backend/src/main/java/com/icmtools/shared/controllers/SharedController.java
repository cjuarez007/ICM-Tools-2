
package com.icmtools.shared.controllers;

import com.icmtools.shared.periods.application.dto.PeriodDto;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import com.icmtools.shared.sociedades.application.services.SociedadService;
import com.icmtools.shared.periods.application.services.PeriodService;


import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/shared")
public class SharedController {

    private final SociedadService sociedadService;
    private final PersonalDivisionService personalDivisionService;
    private final PeriodService periodService;

    public SharedController(
            SociedadService sociedadService,
            PersonalDivisionService personalDivisionService,
            PeriodService periodService) {

        this.sociedadService = sociedadService;
        this.personalDivisionService = personalDivisionService;
        this.periodService = periodService;

    }

    @GetMapping("/societies")
    public ResponseEntity<List<SociedadDto>> getSocieties(
            @RequestParam String email,
            @RequestParam String model) {

        if (email.isBlank() || model.isBlank()) {
            throw new IllegalArgumentException(
                    "Los parámetros email y model son obligatorios."
            );
        }

        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        String normalizedModel = model.toLowerCase(Locale.ROOT);

        var result = sociedadService.getSocietiesExternalTables(
                normalizedEmail,
                normalizedModel
        );

        return ResponseEntity.ok(result);
    }

    @GetMapping("/personneldivisions")
    public ResponseEntity<List<PersonalDivisionDto>> getPersonnelDivisions(
            @RequestParam String email,
            @RequestParam String model,
            @RequestParam String society) {

        if (email.isBlank() || model.isBlank() || society.isBlank()) {
            throw new IllegalArgumentException(
                    "Los parámetros email, model y society son obligatorios."
            );
        }

        var result = personalDivisionService.getPersonnelDExternalTables(
                email,
                model.toLowerCase(Locale.ROOT),
                society
        );

        return ResponseEntity.ok(result);
    }

    @GetMapping("/periods")
    public ResponseEntity<List<PeriodDto>> getExternalPeriods(
            @RequestParam(defaultValue = "2") int limit,
            @RequestParam String model) {

        if (model.isBlank()) {
            throw new IllegalArgumentException(
                    "El parámetro model es obligatorio."
            );
        }

        List<PeriodDto> result = periodService.getPeriods(
                limit,
                model.toLowerCase(Locale.ROOT)
        );

        if (result.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(result);
    }
}
