package com.icmtools.security.application.services;

import com.icmtools.shared.payees.application.services.PayeeService;
import com.icmtools.security.application.dto.SessionStartRequest;
import com.icmtools.security.config.SecurityProperties;
import com.icmtools.security.domain.entities.User;
import com.icmtools.security.shared.domain.enums.ApiErrorCode;
import com.icmtools.security.shared.domain.exceptions.ApplicationException;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Base64;


@Service
public class AuthenticationService {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SecurityProperties securityProperties;
    private final PayeeService payeeService;
    private final ModelPermissionService modelPermissionService;

    public AuthenticationService(
            SecurityProperties securityProperties,
            PayeeService payeeService,
            ModelPermissionService modelPermissionService) {

        this.securityProperties = securityProperties;
        this.payeeService = payeeService;
        this.modelPermissionService = modelPermissionService;
    }

    public User SessionStart(SessionStartRequest request) {

        if (securityProperties.maintenance().enabled()) {
            throw new ApplicationException(
                    ApiErrorCode.SYSTEM_MAINTENANCE
            );
        }

        if (request == null) {
            throw new ApplicationException(
                    ApiErrorCode.ICM_TOKEN_INVALID
            );
        }

        //Decodificar credenciales
        String model = DecodificarCredencial(request.model());
        String user = DecodificarCredencial(request.user());
        String key = DecodificarCredencial(request.key());

        //Validar vigencia
        ValidarVigenciaCredencial(key);

        boolean isAuth;

        try {
            isAuth = payeeService.validate_Payee_byUserEmailAndModel(user, model);

        } catch (Exception ex) {
            // Registrar el error internamente.

            throw new ApplicationException(
                    ApiErrorCode.VALIDATION_SERVICE_ERROR
            );
        }

        if (!isAuth) {
            throw new ApplicationException(
                    ApiErrorCode.USER_NOT_AUTHORIZED
            );
        }

        boolean modelAuthorized = modelPermissionService
                .hasModelPermission(model, user);

        if (!modelAuthorized) {
            throw new ApplicationException(ApiErrorCode.USER_NOT_AUTHORIZED);
        }

        return new User(
                model,
                user.toLowerCase()
        );

    }

    private String DecodificarCredencial(String key) {

        if (key == null || key.isBlank()) {
            throw new ApplicationException(
                    ApiErrorCode.ICM_TOKEN_INVALID
            );
        }

        try {
            byte[] decoded = Base64.getDecoder().decode(key);
            return new String(decoded, StandardCharsets.UTF_8);

        } catch (IllegalArgumentException ex) {
            throw new ApplicationException(
                    ApiErrorCode.ICM_TOKEN_INVALID
            );
        }
    }

    private void ValidarVigenciaCredencial(String key) {

        LocalDateTime fechaCredencial;

        try {
            fechaCredencial = LocalDateTime.parse(
                    key,
                    DATE_FORMATTER
            );

        } catch (DateTimeParseException ex) {
            throw new ApplicationException(
                    ApiErrorCode.ICM_TOKEN_INVALID
            );
        }

        LocalDateTime horaActual = LocalDateTime.now(ZoneOffset.UTC);

        Duration diferencia = Duration.between(
                fechaCredencial,
                horaActual
        );

        if (diferencia.isNegative()) {
            throw new ApplicationException(
                    ApiErrorCode.ICM_TOKEN_INVALID
            );
        }

        if (diferencia.compareTo(Duration.ofMinutes(10)) > 0) {
            throw new ApplicationException(
                    ApiErrorCode.ICM_TOKEN_EXPIRED
            );
        }
    }
}