
package com.icmtools.shared.controllers;

import com.icmtools.backend.appcode.User;
import com.icmtools.integrations.infrastructure.config.IcmProperties;
import com.icmtools.shared.periods.application.dto.PeriodDto;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import com.icmtools.shared.sociedades.application.services.SociedadService;
import com.icmtools.shared.periods.application.services.PeriodService;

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
    private final String debugModel;
    private final PeriodService periodService;

    public SharedController(
            SociedadService sociedadService,
            PersonalDivisionService personalDivisionService,
            IcmProperties icmProperties,
            @Value("${icmtools.dev-user.email:}") String defaultEmail,
            @Value("${icmtools.debug-model:}") String debugModel,
            PeriodService periodService) {

        this.sociedadService = sociedadService;
        this.personalDivisionService = personalDivisionService;
        this.icmProperties = icmProperties;
        this.defaultEmail = defaultEmail;
        this.debugModel = debugModel;
        this.periodService = periodService;

    }

    @GetMapping("/societies")
    public ResponseEntity<List<SociedadDto>> getSocieties(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        User user = currentUser();
        String selectedEmail = firstNonBlank(
                email, user == null ? null : user.getEmail(), defaultEmail);
        String selectedModel = resolveModel(firstNonBlank(
                model, user == null ? null : user.getModel(), icmProperties.femcoep()));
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
        String selectedModel = resolveModel(firstNonBlank(
                model, user == null ? null : user.getModel(), icmProperties.femcoep()));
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

    /** Modelo efectivo; DEBUG se traduce al modelo por defecto configurado. */
    private String resolveModel(String model) {
        if ("DEBUG".equalsIgnoreCase(model)) {
            return firstNonBlank(debugModel, icmProperties.femcoep());
        }
        return model;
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
