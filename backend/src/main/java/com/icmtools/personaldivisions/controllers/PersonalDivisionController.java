package com.icmtools.personaldivisions.controllers;

import com.icmtools.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.personaldivisions.application.services.PersonalDivisionService;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/shared/personneldivisions")
public class PersonalDivisionController {

    private final PersonalDivisionService personalDivisionService;

    public PersonalDivisionController(
            PersonalDivisionService personalDivisionService) {
        this.personalDivisionService = personalDivisionService;
    }

    @GetMapping
    public List<PersonalDivisionDto> getPersonnelDivisions(
            @RequestParam String email,
            @RequestParam String model,
            @RequestParam String society) {

        if (email.isBlank() || model.isBlank() || society.isBlank()) {
            throw new IllegalArgumentException(
                    "Los parámetros email, model y society son obligatorios."
            );
        }

        return personalDivisionService.getPersonnelDExternalTables(
                email,
                model.toLowerCase(Locale.ROOT),
                society
        );
    }
}