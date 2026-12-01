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
@RequestMapping("/shared/societies")
public class SociedadController {

    private final SociedadService sociedadService;

    public SociedadController(
            SociedadService sociedadService) {

        this.sociedadService = sociedadService;
    }

    @GetMapping
    public List<SociedadDto> getSocieties(
            @RequestParam(required = false) String email,  @RequestParam(required = false) String model) {

        // if (email.isBlank() || model.isBlank()) {
        //     throw new IllegalArgumentException(
        //             "Los parámetros email y model son obligatorios."
        //     );
        // }
        // Mientras no exista login, se usan el usuario y modelo configurados
        String effectiveEmail = (email == null || email.isBlank())
                ? "generico@oxxo.com"
                : email;
        String effectiveModel = (model == null || model.isBlank())
                ? "femcoepdev"
                : model;

        System.out.println("Email: " + email + ", Model: " + model);

        // String normalizedEmail = email.toLowerCase(Locale.ROOT);
        // String normalizedModel = model.toLowerCase(Locale.ROOT);

        String normalizedEmail = effectiveEmail.toLowerCase(Locale.ROOT);
        String normalizedModel = effectiveModel.toLowerCase(Locale.ROOT);

        // return sociedadService.getSocietiesExternalTables(
        //         effectiveEmail,
        //         effectiveModel
        // );
        return sociedadService.getSocietiesExternalTables(
                normalizedEmail,
                normalizedModel
        );
    }
}