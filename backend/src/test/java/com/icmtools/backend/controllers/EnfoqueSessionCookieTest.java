package com.icmtools.backend.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.config.IcmToolsProperties;
import com.icmtools.backend.security.CsrfTokenValidator;
import com.icmtools.backend.services.CatalogImportService;
import com.icmtools.backend.services.EnfoqueService;
import com.icmtools.backend.services.MessageService;
import com.icmtools.backend.services.SanitizationService;
import com.icmtools.backend.services.SftpService;

class EnfoqueSessionCookieTest {
    @TempDir
    Path root;

    @Test
    void newBrowserReceivesBothCookiesAndCanSubmitToken() throws Exception {
        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(root.toString());
        tomcat.setPort(0);
        tomcat.getConnector();
        Context context = tomcat.addContext("", root.toString());
        AnnotationConfigWebApplicationContext spring = new AnnotationConfigWebApplicationContext();
        spring.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("test", Map.of("test.uploadRoot", root.resolve("uploads").toString())));
        spring.register(TestConfiguration.class);
        Tomcat.addServlet(context, "dispatcher", new DispatcherServlet(spring));
        context.addServletMappingDecoded("/", "dispatcher");

        try {
            tomcat.start();
            int port = tomcat.getConnector().getLocalPort();
            HttpClient client = HttpClient.newHttpClient();
            HttpResponse<String> tokenResponse = client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/enfoque/csrf"))
                            .GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, tokenResponse.statusCode());
            List<String> cookies = tokenResponse.headers().allValues("Set-Cookie");
            assertTrue(cookies.stream().anyMatch(cookie -> cookie.startsWith("JSESSIONID=")));
            assertTrue(cookies.stream().anyMatch(cookie -> cookie.startsWith("__RequestVerificationToken=")));

            String cookieHeader = String.join("; ", cookies.stream()
                    .map(cookie -> cookie.split(";", 2)[0]).toList());
            String token = new ObjectMapper().readTree(tokenResponse.body()).get("token").asText();
            HttpResponse<String> importResponse = client.send(HttpRequest.newBuilder(
                            URI.create("http://localhost:" + port + "/api/enfoque/insertar"))
                    .header("Cookie", cookieHeader)
                    .header(CsrfTokenValidator.HEADER_NAME, token)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"FileType\":\"Enfoque\",\"Extension\":\".csv\","
                                    + "\"Society\":\"\",\"PersonnelDivision\":\"\"}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, importResponse.statusCode());
        } finally {
            tomcat.stop();
            tomcat.destroy();
        }
    }

    @Configuration
    @EnableWebMvc
    static class TestConfiguration {
        @Bean
        EnfoqueController enfoqueController(@Value("${test.uploadRoot}") String uploadRoot) {
            IcmToolsProperties props = new IcmToolsProperties();
            props.getDevUser().setEmail("user@example.test");
            return new EnfoqueController(props, new CsrfTokenValidator(), new SanitizationService(),
                    mock(CatalogImportService.class), mock(EnfoqueService.class),
                    new MessageService(props), mock(Log.class), null, mock(SftpService.class),
                    uploadRoot);
        }
    }
}
