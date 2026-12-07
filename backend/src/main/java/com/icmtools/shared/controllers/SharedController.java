
package com.icmtools.shared.controllers;

import com.icmtools.security.domain.entities.User;
import com.icmtools.shared.periods.application.dto.PeriodDto;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import com.icmtools.shared.sociedades.application.services.SociedadService;
import com.icmtools.shared.periods.application.services.PeriodService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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
            @AuthenticationPrincipal User user) {

        var result = sociedadService.getSocietiesExternalTables(
                user.email().toLowerCase(Locale.ROOT),
                user.model().toLowerCase(Locale.ROOT)
        );

        if (result.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/personneldivisions")
    public ResponseEntity<List<PersonalDivisionDto>> getPersonnelDivisions(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String society) {

        if (society.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Se requiere society");
        }

        var result = personalDivisionService.getPersonnelDExternalTables(
                user.email().toLowerCase(Locale.ROOT),
                user.model().toLowerCase(Locale.ROOT),
                society
        );

        if (result.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/periods")
    public ResponseEntity<List<PeriodDto>> getExternalPeriods(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "2") int limit) {

        List<PeriodDto> result = periodService.getPeriods(
                limit,
                user.model().toLowerCase(Locale.ROOT)
        );

        if (result.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(result);
    }
}
