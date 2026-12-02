package com.icmtools.backend.config;

import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuracion equivalente al Web.config del sistema legado
 * (PGSQL_CONNECTION, SFTP, correo, rutas de archivos y mensajes).
 */
@ConfigurationProperties(prefix = "icmtools")
public class IcmToolsProperties {

    private String debugModel = "femcoepdev";
    private final Datasource icm = new Datasource();
    private final DevUser devUser = new DevUser();
    private final Mail mail = new Mail();
    private Map<String, Map<String, String>> messages = new LinkedHashMap<>();

    public String getDebugModel() { return debugModel; }
    public void setDebugModel(String debugModel) { this.debugModel = debugModel; }
    public Datasource getIcm() { return icm; }
    public DevUser getDevUser() { return devUser; }
    public Mail getMail() { return mail; }
    public Map<String, Map<String, String>> getMessages() { return messages; }
    public void setMessages(Map<String, Map<String, String>> messages) { this.messages = messages; }

    public String formatMessage(String pantalla, String clave, Object... args) {
        for (var screen : messages.entrySet()) {
            if (pantalla.equalsIgnoreCase(screen.getKey())) {
                for (var message : screen.getValue().entrySet()) {
                    if (clave.equalsIgnoreCase(message.getKey())) {
                        String template = message.getValue();
                        return args.length == 0 ? template : MessageFormat.format(template, args);
                    }
                }
            }
        }
        return clave;
    }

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

    public static class DevUser {
        private String email = "";
        private String model = "DEBUG";

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
    }

    public static class Mail {
        /** Destinatario adicional que siempre recibe el correo de confirmacion. */
        private String to = "";
        public String getTo() { return to; }
        public void setTo(String to) { this.to = to; }
    }
}
