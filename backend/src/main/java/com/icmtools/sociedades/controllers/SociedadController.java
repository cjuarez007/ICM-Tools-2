package com.icmtools.sociedades.controllers;

import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.CustomService;
import com.icmtools.sociedades.application.dto.SociedadDto;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpSession;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/shared/societies")
public class SociedadController {

    private final CustomService customService;

    public SociedadController(CustomService customService) {
        this.customService = customService;
    }

    @GetMapping
    public List<Map<String, Object>> getSocieties(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        User user = currentUser();
        String selectedEmail = email == null || email.isBlank()
                ? (user == null ? null : user.getEmail()) : email;
        String selectedModel = model == null || model.isBlank()
                ? (user == null ? null : user.getModel()) : model;

        if (selectedEmail == null || selectedEmail.isBlank()
                || selectedModel == null || selectedModel.isBlank()) {
            throw new IllegalArgumentException(
                    "Los parámetros email y model son obligatorios.");
        }

        return customService.getSocieties(selectedModel, selectedEmail).stream()
                .map(this::mapSociety)
                .toList();
    }

    private Map<String, Object> mapSociety(SociedadDto society) {
        return Map.of(
                "value", society.IDSociety(),
                "text", society.Description(),
                "label", society.Description());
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