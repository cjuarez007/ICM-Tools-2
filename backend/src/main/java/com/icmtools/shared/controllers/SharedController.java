
package com.icmtools.shared.controllers;

import com.icmtools.backend.appcode.User;
import com.icmtools.integrations.infrastructure.config.IcmProperties;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import com.icmtools.shared.sociedades.application.services.SociedadService;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/shared")
public class SharedController {

    private final SociedadService sociedadService;
    private final PersonalDivisionService personalDivisionService;
    private final IcmProperties icmProperties;
    private final String defaultEmail;

    public SharedController(
            SociedadService sociedadService,
            PersonalDivisionService personalDivisionService,
            IcmProperties icmProperties,
            @Value("${icmtools.dev-user.email:}") String defaultEmail) {

        this.sociedadService = sociedadService;
        this.personalDivisionService = personalDivisionService;
        this.icmProperties = icmProperties;
        this.defaultEmail = defaultEmail;
    }

    @GetMapping("/societies")
    public ResponseEntity<List<SociedadDto>> getSocieties(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        User user = currentUser();
        String selectedEmail = firstNonBlank(
                email, user == null ? null : user.getEmail(), defaultEmail);
        String selectedModel = firstNonBlank(
                model, user == null ? null : user.getModel(), icmProperties.femcoep());
        if (selectedEmail == null || selectedModel == null) {
            throw new IllegalArgumentException(
                    "Los parámetros email y model son obligatorios."
            );
        }

        String normalizedEmail = selectedEmail.toLowerCase(Locale.ROOT);
        String normalizedModel = selectedModel.toLowerCase(Locale.ROOT);

        var result = sociedadService.getSocietiesExternalTables(
                normalizedEmail,
                normalizedModel
        );

        return ResponseEntity.ok(result);
    }

    @GetMapping("/personneldivisions")
    public ResponseEntity<List<PersonalDivisionDto>> getPersonnelDivisions(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model,
            @RequestParam String society) {

        User user = currentUser();
        String selectedEmail = firstNonBlank(
                email, user == null ? null : user.getEmail(), defaultEmail);
        String selectedModel = firstNonBlank(
                model, user == null ? null : user.getModel(), icmProperties.femcoep());
        if (selectedEmail == null || selectedModel == null || society.isBlank()) {
            throw new IllegalArgumentException(
                    "Los parámetros email, model y society son obligatorios."
            );
        }

        var result = personalDivisionService.getPersonnelDExternalTables(
                selectedEmail,
                selectedModel.toLowerCase(Locale.ROOT),
                society
        );

        return ResponseEntity.ok(result);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private User currentUser() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return null;
        }
        HttpSession session = servletAttributes.getRequest().getSession(false);
        if (session == null) {
            return null;
        }
        Object user = session.getAttribute("User");
        return user instanceof User appUser ? appUser : null;
    }
}
