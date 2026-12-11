package com.icmtools.security.infrastructure;

import com.icmtools.security.application.dto.SessionStartRequest;
import com.icmtools.security.application.services.AuthenticationService;
import com.icmtools.security.domain.entities.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthenticationService authenticationService;
    private final SecurityContextRepository securityContextRepository;
    private final CookieCsrfTokenRepository csrfTokenRepository;

    public AuthController(
            AuthenticationService authenticationService,
            SecurityContextRepository securityContextRepository,
            CookieCsrfTokenRepository csrfTokenRepository) {

        this.authenticationService = authenticationService;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    @PostMapping("/session")
    public ResponseEntity<Void> sessionStart(
            @RequestBody SessionStartRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        User user = authenticationService.SessionStart(request);

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        user,
                        null,
                        List.of()
                );

        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        // Crea la sesión y cambia su identificador.
        httpRequest.getSession(true);
        httpRequest.changeSessionId();

        // Persiste la autenticación en la sesión HTTP.
        securityContextRepository.saveContext(
                context,
                httpRequest,
                httpResponse
        );

        // El token anterior debe renovarse después de autenticar.
        csrfTokenRepository.saveToken(
                null,
                httpRequest,
                httpResponse
        );

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<User> getCurrentUser(
            @AuthenticationPrincipal User user) {

        return ResponseEntity.ok(user);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            HttpServletRequest request,
            HttpServletResponse response) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null &&
                authentication.isAuthenticated() &&
                authentication.getPrincipal() instanceof User user) {


        }

        new SecurityContextLogoutHandler()
                .logout(request, response, authentication);

        csrfTokenRepository.saveToken(null, request, response);

        return ResponseEntity.noContent().build();
    }
}
