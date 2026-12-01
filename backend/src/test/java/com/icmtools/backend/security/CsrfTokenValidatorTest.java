package com.icmtools.backend.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import jakarta.servlet.http.Cookie;

class CsrfTokenValidatorTest {
    @Test
    void requiresIssuedTokenInSameSessionHeaderAndCookie() {
        CsrfTokenValidator validator = new CsrfTokenValidator();
        MockHttpSession session = new MockHttpSession();
        String token = validator.tokenForSession(session);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        request.addHeader(CsrfTokenValidator.HEADER_NAME, token);
        request.setCookies(new Cookie(CsrfTokenValidator.COOKIE_NAME, token));
        assertTrue(validator.isValid(request));

        request.setSession(new MockHttpSession());
        assertFalse(validator.isValid(request));
        request.setSession(session);
        request.setCookies(new Cookie(CsrfTokenValidator.COOKIE_NAME, "otro"));
        assertFalse(validator.isValid(request));
        request.setCookies(new Cookie(CsrfTokenValidator.COOKIE_NAME, token));
        request.removeHeader(CsrfTokenValidator.HEADER_NAME);
        request.addHeader(CsrfTokenValidator.HEADER_NAME, "otro");
        assertFalse(validator.isValid(request));
    }

    @Test
    void rejectsForgedMatchingHeaderAndCookie() {
        CsrfTokenValidator validator = new CsrfTokenValidator();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(new MockHttpSession());
        request.addHeader(CsrfTokenValidator.HEADER_NAME, "falso");
        request.setCookies(new Cookie(CsrfTokenValidator.COOKIE_NAME, "falso"));
        assertFalse(validator.isValid(request));
    }
}
