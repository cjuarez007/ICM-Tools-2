package com.icmtools.backend.security;

import org.springframework.stereotype.Component;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Validacion antiforgery equivalente a System.Web.Helpers.AntiForgery.Validate:
 * compara el encabezado X-XSRF-Token con la cookie __RequestVerificationToken.
 */
@Component
public class CsrfTokenValidator {

    public static final String HEADER_NAME = "X-XSRF-Token";
    public static final String COOKIE_NAME = "__RequestVerificationToken";

    public boolean isValid(HttpServletRequest request) {
        String headerToken = request.getHeader(HEADER_NAME);
        if (headerToken == null || headerToken.isBlank()) {
            return false;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return false;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName())) {
                return headerToken.equals(cookie.getValue());
            }
        }
        return false;
    }
}
