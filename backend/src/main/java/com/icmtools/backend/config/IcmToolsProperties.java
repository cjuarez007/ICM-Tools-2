package com.icmtools.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuracion de catalogos, modelo de desarrollo y correo de Enfoque.
 */
@ConfigurationProperties(prefix = "icmtools")
public class IcmToolsProperties {

    private String debugModel = "femcoepdev";
    private final Datasource icm = new Datasource();
    private final Mail mail = new Mail();

    public String getDebugModel() { return debugModel; }
    public void setDebugModel(String debugModel) { this.debugModel = debugModel; }
    public Datasource getIcm() { return icm; }
    public Mail getMail() { return mail; }

    public static class Datasource {
        private String url = "";
        private String username = "";
        private String password = "";
        private String driverClassName = "";

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getDriverClassName() { return driverClassName; }
        public void setDriverClassName(String driverClassName) { this.driverClassName = driverClassName; }
        public boolean isConfigured() { return url != null && !url.isBlank(); }
    }

    public static class Mail {
        /** Destinatario adicional que siempre recibe el correo de confirmacion. */
        private String to = "";
        public String getTo() { return to; }
        public void setTo(String to) { this.to = to; }
    }
}
