package com.icmtools.sociedades.controllers;

import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.CustomService;
import com.icmtools.integrations.infrastructure.config.IcmProperties;
import com.icmtools.shared.sociedades.application.dto.SociedadDto;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpSession;

import java.util.List;

@RestController
@RequestMapping("/api/shared/societies")
public class SociedadController {

    private final CustomService customService;
    private final IcmProperties icmProperties;
    private final String defaultEmail;

    public SociedadController(
            CustomService customService,
            IcmProperties icmProperties,
            @Value("${icmtools.dev-user.email:}") String defaultEmail) {

        this.customService = customService;
        this.icmProperties = icmProperties;
        this.defaultEmail = defaultEmail;
    }

    @GetMapping
    public List<SociedadDto> getSocieties(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        // Prioridad: parámetro, usuario en sesión, configuración de desarrollo
        User user = currentUser();
        String selectedEmail = firstNonBlank(email,
                user == null ? null : user.getEmail(), defaultEmail);
        String selectedModel = firstNonBlank(model,
                user == null ? null : user.getModel(), icmProperties.femcoep());

        if (selectedEmail == null || selectedModel == null) {
            throw new IllegalArgumentException(
                    "Los parámetros email y model son obligatorios.");
        }

        return customService.getSocieties(selectedModel, selectedEmail);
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

// TODO: Integracion de autenticacion pendiente. El email y model pueden resolverse
// temporalmente desde la sesion "User", pero no deben considerarse definitivos hasta
// que exista la implementacion real de usuario/autenticacion.
