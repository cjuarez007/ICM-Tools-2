
package com.icmtools.shared.controllers;

import com.icmtools.backend.appcode.User;
import com.icmtools.integrations.infrastructure.config.IcmProperties;
import com.icmtools.shared.periods.application.dto.PeriodDto;
import com.icmtools.shared.periods.application.services.PeriodService;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import com.icmtools.shared.sociedades.application.services.SociedadService;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController("societiesAndDivisionsController")
public class SharedController {

    private final SociedadService sociedadService;
    private final PersonalDivisionService personalDivisionService;
    private final IcmProperties icmProperties;
    private final PeriodService periodService;
    private final String defaultEmail;
    private final String debugModel;

    public SharedController(
            SociedadService sociedadService,
            PersonalDivisionService personalDivisionService,
            IcmProperties icmProperties,
            PeriodService periodService,
            @Value("${icmtools.dev-user.email:}") String defaultEmail,
            @Value("${icmtools.debug-model:}") String debugModel) {

        this.sociedadService = sociedadService;
        this.personalDivisionService = personalDivisionService;
        this.icmProperties = icmProperties;
        this.periodService = periodService;
        this.defaultEmail = defaultEmail;
        this.debugModel = debugModel;
    }

    @GetMapping("/api/shared/societies")
    public ResponseEntity<List<SociedadDto>> getSessionSocieties(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {
        if (email == null && model == null) {
            User user = currentUser();
            if (user == null || firstNonBlank(user.getEmail()) == null || firstNonBlank(user.getModel()) == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Se requiere un usuario de sesión con correo y modelo");
            }
            return getSocieties(user.getEmail(), user.getModel());
        }
        if (firstNonBlank(email) == null || firstNonBlank(model) == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Se requieren email y model.");
        }
        return getSocieties(email, model);
    }

    @GetMapping("/shared/societies")
    public ResponseEntity<List<SociedadDto>> getSocieties(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        User user = currentUser();
        String selectedEmail = firstNonBlank(
                email, user == null ? null : user.getEmail(), defaultEmail);
        String selectedModel = resolveModel(firstNonBlank(
                model, user == null ? null : user.getModel(), icmProperties.femcoep()));
        if (selectedEmail == null || selectedModel == null) {
            if (email == null && model == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Se requiere un usuario de sesión con correo y modelo");
            }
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

    @GetMapping("/shared/personneldivisions")
    public ResponseEntity<List<PersonalDivisionDto>> getPersonnelDivisions(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model,
            @RequestParam String society) {

        return ResponseEntity.ok(loadPersonnelDivisions(email, model, society));
    }

    @GetMapping("/shared/personneldivisionsex")
    public Map<String, Object> getPersonnelDivisionsEx(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model,
            @RequestParam String society) {
        return divisionOptions(loadPersonnelDivisions(email, model, society));
    }

    @GetMapping("/api/shared/personneldivisions")
    public Map<String, Object> getPersonnelDivisionOptions(@RequestParam("Society") String society,
            @RequestParam(required = false) String email, @RequestParam(required = false) String model) {
        String selectedEmail = firstNonBlank(email, defaultEmail);
        String selectedModel = firstNonBlank(model, icmProperties.femcoep());
        if (society.isBlank() || selectedEmail == null || selectedModel == null) {
            throw new IllegalArgumentException("Los parámetros email, model y Society son obligatorios.");
        }
        return divisionOptions(personalDivisionService.getPersonnelDExternalTables(
                selectedEmail.toLowerCase(Locale.ROOT), selectedModel.toLowerCase(Locale.ROOT), society));
    }

    private Map<String, Object> divisionOptions(List<PersonalDivisionDto> rows) {
        var divisions = rows.stream()
                .map(division -> Map.of("PersonnelDivisionValue", division.personalDivision(),
                        "PersonnelDivisionName", division.description()))
                .toList();
        return Map.of("l", divisions);
    }

    @GetMapping("/api/shared/allpersonneldivisionsex")
    public Map<String, Object> getAllPersonnelDivisionsEx(@RequestParam("Society") String society) {
        return getPersonnelDivisionsEx(null, null, society);
    }

    @GetMapping({"/shared/periods", "/api/shared/periods"})
    public ResponseEntity<List<PeriodDto>> getExternalPeriods(
            @RequestParam(defaultValue = "2") int limit, @RequestParam String model) {
        if (model.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El parámetro model es obligatorio.");
        }
        var periods = periodService.getPeriods(limit, model.toLowerCase(Locale.ROOT));
        return periods.isEmpty() ? ResponseEntity.noContent().build() : ResponseEntity.ok(periods);
    }

    private List<PersonalDivisionDto> loadPersonnelDivisions(String email, String model, String society) {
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

        return personalDivisionService.getPersonnelDExternalTables(
                selectedEmail,
                selectedModel.toLowerCase(Locale.ROOT),
                society
        );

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
}
