package com.icmtools.backend.customservice;

import com.icmtools.payees.application.services.PayeeService;
import com.icmtools.shared.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.shared.personaldivisions.application.services.PersonalDivisionService;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;
import com.icmtools.shared.sociedades.application.services.SociedadService;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

/**
 * Adaptación Java de las funciones compartidas de CustomServiceClass.
 * Delega a los servicios existentes y no modifica ni duplica sus consultas.
 */
@Service
public class CustomService {

    private final PayeeService payeeService;
    private final SociedadService sociedadService;
    private final PersonalDivisionService personalDivisionService;

    public CustomService(PayeeService payeeService,
                         SociedadService sociedadService,
                         PersonalDivisionService personalDivisionService) {
        this.payeeService = payeeService;
        this.sociedadService = sociedadService;
        this.personalDivisionService = personalDivisionService;
    }

    public String normalizeModel(String model) {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("El modelo no puede estar vacío.");
        }

        return "DEBUG".equalsIgnoreCase(model)
                ? "femcoepdev"
                : model.toLowerCase(Locale.ROOT);
    }

    public String getPayeeByUserEmail(String userEmail, String model) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new IllegalArgumentException("El correo de usuario no puede estar vacío.");
        }

        String normalizedModel = normalizeModel(model);
        return payeeService.getPayeeByUserEmail(userEmail, normalizedModel)
                .orElse(null);
    }

    public List<SociedadDto> getSocieties(String model, String userEmail) {
        String normalizedModel = normalizeModel(model);
        return sociedadService.getSocietiesExternalTables(userEmail, normalizedModel);
    }

    public List<PersonalDivisionDto> getPersonnelDivisions(String model,
                                                           String userEmail,
                                                           String society) {
        if (society == null || society.isBlank()) {
            throw new IllegalArgumentException("La sociedad no puede estar vacía.");
        }

        String normalizedModel = normalizeModel(model);
        return personalDivisionService.getPersonnelDExternalTables(
                userEmail,
                normalizedModel,
                society);
    }

    // TODO: Integracion de autenticacion pendiente. El email recibido aun puede venir
    // temporalmente por parametro o desde la sesion; no es una fuente final autenticada.
}
