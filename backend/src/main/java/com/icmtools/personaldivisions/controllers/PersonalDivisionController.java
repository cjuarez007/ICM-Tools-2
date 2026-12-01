package com.icmtools.personaldivisions.controllers;

import com.icmtools.personaldivisions.application.dto.PersonalDivisionDto;
import com.icmtools.backend.customservice.CustomService;
import com.icmtools.backend.appcode.User;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpSession;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/shared")
public class PersonalDivisionController {

    private final CustomService customService;

    public PersonalDivisionController(CustomService customService) {
        this.customService = customService;
    }

    @GetMapping("/personneldivisions")
    public Map<String, Object> getPersonnelDivisions(
            @RequestParam(required = false) String Society,
            @RequestParam(required = false) String society,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        String selectedSociety = Society == null ? society : Society;
        if (selectedSociety == null || selectedSociety.isBlank()) {
            throw new IllegalArgumentException("El parámetro Society es obligatorio.");
        }

        // TODO: Integracion de autenticacion pendiente. El email y model aun no se deben tomar
        // como datos definitivos: mientras no exista autenticacion real, pueden recibir parametros
        // o resolverse temporalmente desde la sesion "User".
        if (email == null || email.isBlank() || model == null || model.isBlank()) {
            User currentUser = currentUser();
            if (currentUser != null) {
                email = currentUser.getEmail();
                model = currentUser.getModel();
            }
        }

        List<PersonalDivisionDto> divisions = customService.getPersonnelDivisions(
                model,
                email,
                selectedSociety);

        return Map.of("l", mapDivisions(divisions));
    }

    @GetMapping("/personneldivisionsex")
    public Map<String, Object> getPersonnelDivisionsEx(
            @RequestParam(required = false) String Society,
            @RequestParam(required = false) String society,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        String selectedSociety = Society == null ? society : Society;
        if (selectedSociety == null || selectedSociety.isBlank()) {
            throw new IllegalArgumentException("El parámetro Society es obligatorio.");
        }

        // TODO: Integracion de autenticacion pendiente. El email y model aun no se deben tomar
        // como datos definitivos: mientras no exista autenticacion real, pueden recibir parametros
        // o resolverse temporalmente desde la sesion "User".
        if (email == null || email.isBlank() || model == null || model.isBlank()) {
            User currentUser = currentUser();
            if (currentUser != null) {
                email = currentUser.getEmail();
                model = currentUser.getModel();
            }
        }

        List<PersonalDivisionDto> divisions = customService.getPersonnelDivisions(
                model,
                email,
                selectedSociety);

        return Map.of("l", mapDivisions(divisions));
    }

    @GetMapping("/allpersonneldivisionsex")
    public Map<String, Object> getAllPersonnelDivisionsEx(
            @RequestParam(required = false) String Society,
            @RequestParam(required = false) String society,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String model) {

        String selectedSociety = Society == null ? society : Society;
        if (selectedSociety == null || selectedSociety.isBlank()) {
            throw new IllegalArgumentException("El parámetro Society es obligatorio.");
        }

        User user = currentUser();
        String selectedEmail = email == null || email.isBlank()
                ? (user == null ? null : user.getEmail()) : email;
        String selectedModel = model == null || model.isBlank()
                ? (user == null ? null : user.getModel()) : model;

        List<PersonalDivisionDto> divisions = customService.getPersonnelDivisions(
                selectedModel,
                selectedEmail,
                selectedSociety);

        return Map.of("l", mapDivisions(divisions));
    }

    private List<Map<String, Object>> mapDivisions(List<PersonalDivisionDto> divisions) {
        return divisions.stream()
                .map(division -> Map.<String, Object>of(
                        "PersonnelDivisionValue", division.personalDivision(),
                        "PersonnelDivisionName", division.description()))
                .toList();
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