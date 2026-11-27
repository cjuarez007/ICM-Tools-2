package com.icmtools.sociedades.controllers;

import com.icmtools.integrations.infrastructure.config.IcmProperties;
import com.icmtools.sociedades.application.dto.SociedadDto;
import com.icmtools.sociedades.application.services.SociedadService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/shared/societies")
public class SociedadController {

    private final SociedadService sociedadService;
    private final IcmProperties icmProperties;
    private final String defaultEmail;

    public SociedadController(
            SociedadService sociedadService,
            IcmProperties icmProperties,
            @Value("${icmtools.dev-user.email:}") String defaultEmail) {

        this.sociedadService = sociedadService;
        this.icmProperties = icmProperties;
        this.defaultEmail = defaultEmail;
    }

    @GetMapping
    public List<SociedadDto> getSocieties(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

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

        return sociedadService.getSocietiesExternalTables(
                normalizedEmail,
                normalizedModel
        );
    }
}