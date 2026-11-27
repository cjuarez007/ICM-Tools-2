package com.icmtools.sociedades.controllers;

import com.icmtools.sociedades.application.dto.SociedadDto;
import com.icmtools.sociedades.application.services.SociedadService;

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

    public SociedadController(
            SociedadService sociedadService) {

        this.sociedadService = sociedadService;
    }

    @GetMapping
    public List<SociedadDto> getSocieties(
            @RequestParam String email,  @RequestParam String model) {

        if (email.isBlank() || model.isBlank()) {
            throw new IllegalArgumentException(
                    "Los parámetros email y model son obligatorios."
            );
        }

        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        String normalizedModel = model.toLowerCase(Locale.ROOT);

        return sociedadService.getSocietiesExternalTables(
                normalizedEmail,
                normalizedModel
        );
    }
}