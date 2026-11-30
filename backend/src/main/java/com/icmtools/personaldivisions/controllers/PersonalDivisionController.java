package com.icmtools.personaldivisions.controllers;

import com.icmtools.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.backend.customservice.CustomService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/shared/personneldivisions")
public class PersonalDivisionController {

    private final CustomService customService;

    public PersonalDivisionController(CustomService customService) {
        this.customService = customService;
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

        return customService.getPersonnelDivisions(model, email, society);
    }
}