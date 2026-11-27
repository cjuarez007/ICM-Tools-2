package com.icmtools.backend.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.stereotype.Component;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Valida el token de la sesion contra el encabezado y la cookie antiforgery.
 */
@Component
public class CsrfTokenValidator {

    public static final String HEADER_NAME = "X-XSRF-Token";
    public static final String COOKIE_NAME = "__RequestVerificationToken";
    private static final String SESSION_KEY = CsrfTokenValidator.class.getName() + ".token";
    private final SecureRandom random = new SecureRandom();

    public String tokenForSession(HttpSession session) {
        synchronized (session) {
            Object existing = session.getAttribute(SESSION_KEY);
            if (existing instanceof String token) {
                return token;
            }
            byte[] bytes = new byte[32];
            random.nextBytes(bytes);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(SESSION_KEY, token);
            return token;
        }
    }

    public boolean isValid(HttpServletRequest request) {
        String headerToken = request.getHeader(HEADER_NAME);
        HttpSession session = request.getSession(false);
        Object expected = session == null ? null : session.getAttribute(SESSION_KEY);
        if (headerToken == null || headerToken.isBlank() || !(expected instanceof String token)
                || !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),
                        headerToken.getBytes(StandardCharsets.UTF_8))) {
            return false;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return false;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName())) {
                return MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),
                        cookie.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return false;
    }
}
