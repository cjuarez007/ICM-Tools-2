
package com.icmtools.shared.controllers;

import com.icmtools.shared.periods.application.dto.PeriodDto;
import com.icmtools.backend.appcode.User;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import com.icmtools.shared.sociedades.application.services.SociedadService;
import com.icmtools.shared.periods.application.services.PeriodService;


import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController("societiesAndDivisionsController")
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
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model,
            HttpServletRequest request) {

        if (email == null && model == null) {
            HttpSession session = request.getSession(false);
            Object sessionUser = session == null ? null : session.getAttribute("User");
            if (!(sessionUser instanceof User user)
                    || user.getEmail() == null || user.getEmail().isBlank()
                    || user.getModel() == null || user.getModel().isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Se requiere un usuario de sesion con correo y modelo");
            }
            email = user.getEmail();
            model = "DEBUG".equalsIgnoreCase(user.getModel()) ? "femcoepdev" : user.getModel();
        }

        if (email == null || model == null || email.isBlank() || model.isBlank()) {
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

    @GetMapping(value = "/personneldivisions", params = "society")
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

    @GetMapping(value = {"/personneldivisions", "/personneldivisionsex", "/allpersonneldivisionsex"}, params = "Society")
    public Map<String, Object> getDivisionOptions(@RequestParam("Society") String society,
                                                  HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("User") instanceof User user)
                || user.getEmail() == null || user.getEmail().isBlank()
                || user.getModel() == null || user.getModel().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Se requiere un usuario de sesion con correo y modelo");
        }
        String model = "DEBUG".equalsIgnoreCase(user.getModel()) ? "femcoepdev" : user.getModel();
        var divisions = personalDivisionService.getPersonnelDExternalTables(
                user.getEmail().toLowerCase(Locale.ROOT), model.toLowerCase(Locale.ROOT), society);
        return Map.of("l", divisions.stream().map(division -> Map.of(
                "PersonnelDivisionValue", division.personalDivision(),
                "PersonnelDivisionName", division.description())).toList());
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
