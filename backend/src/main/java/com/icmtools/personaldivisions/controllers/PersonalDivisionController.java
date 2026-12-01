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
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model,
            @RequestParam("Society") String society) {

        // if (email.isBlank() || model.isBlank() || society.isBlank()) {
        //     throw new IllegalArgumentException(
        //             "Los parámetros email, model y society son obligatorios."
        //     );
        // }

        if (society == null || society.isBlank()) {
            throw new IllegalArgumentException(
                    "El parámetro Society es obligatorio."
            );
        }

        // Mientras no exista login, se usan el usuario y modelo configurados
        String effectiveEmail = (email == null || email.isBlank())
                ? "generico@oxxo.com"
                : email;
        String effectiveModel = (model == null || model.isBlank())
                ? "femcoepdev"
                : model;

        if (effectiveEmail == null || effectiveEmail.isBlank()
                || effectiveModel == null || effectiveModel.isBlank()) {
            throw new IllegalArgumentException(
                    "Los parámetros email y model son obligatorios."
            );
        }

        String normalizedEmail = effectiveEmail.toLowerCase(Locale.ROOT);
        String normalizedModel = effectiveModel.toLowerCase(Locale.ROOT);

        return personalDivisionService.getPersonnelDExternalTables(
                normalizedEmail,
                normalizedModel,
                society
        );
    }
}