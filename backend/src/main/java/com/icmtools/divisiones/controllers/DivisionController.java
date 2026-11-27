package com.icmtools.divisiones.controllers;

import com.icmtools.divisiones.application.dto.PersonnelDivisionsResponseDto;
import com.icmtools.divisiones.application.services.DivisionService;
import com.icmtools.integrations.infrastructure.config.IcmProperties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@RestController
@RequestMapping("/api/shared/personneldivisions")
public class DivisionController {

    private final DivisionService divisionService;
    private final IcmProperties icmProperties;
    private final String defaultEmail;

    public DivisionController(
            DivisionService divisionService,
            IcmProperties icmProperties,
            @Value("${icmtools.dev-user.email:}") String defaultEmail) {

        this.divisionService = divisionService;
        this.icmProperties = icmProperties;
        this.defaultEmail = defaultEmail;
    }

    @GetMapping
    public PersonnelDivisionsResponseDto getPersonnelDivisions(
            @RequestParam("Society") String society,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        if (society == null || society.isBlank()) {
            throw new IllegalArgumentException(
                    "El parámetro Society es obligatorio."
            );
        }

        // Mientras no exista login, se usan el usuario y modelo configurados
        String effectiveEmail = (email == null || email.isBlank())
                ? defaultEmail
                : email;
        String effectiveModel = (model == null || model.isBlank())
                ? icmProperties.femcoep()
                : model;

        if (effectiveEmail == null || effectiveEmail.isBlank()
                || effectiveModel == null || effectiveModel.isBlank()) {
            throw new IllegalArgumentException(
                    "Los parámetros email y model son obligatorios."
            );
        }

        String normalizedEmail = effectiveEmail.toLowerCase(Locale.ROOT);
        String normalizedModel = effectiveModel.toLowerCase(Locale.ROOT);

        return new PersonnelDivisionsResponseDto(
                divisionService.getPersonnelDivisionsBySociety(
                        normalizedEmail,
                        normalizedModel,
                        society
                )
        );
    }
}
