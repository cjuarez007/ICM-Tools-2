package com.icmtools.backend.config;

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
    private final Datasource pgsql = new Datasource();
    private final Datasource icm = new Datasource();
    private final Files files = new Files();
    private final DevUser devUser = new DevUser();
    private final Sftp sftp = new Sftp();
    private final Mail mail = new Mail();
    private Map<String, Map<String, String>> messages = new LinkedHashMap<>();

    public String getDebugModel() { return debugModel; }
    public void setDebugModel(String debugModel) { this.debugModel = debugModel; }
    public Datasource getPgsql() { return pgsql; }
    public Datasource getIcm() { return icm; }
    public Files getFiles() { return files; }
    public DevUser getDevUser() { return devUser; }
    public Sftp getSftp() { return sftp; }
    public Mail getMail() { return mail; }
    public Map<String, Map<String, String>> getMessages() { return messages; }
    public void setMessages(Map<String, Map<String, String>> messages) { this.messages = messages; }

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

    public static class Files {
        private String uploadDir = "./data/uploads";
        private String outputDir = "./data/output";

        public String getUploadDir() { return uploadDir; }
        public void setUploadDir(String uploadDir) { this.uploadDir = uploadDir; }
        public String getOutputDir() { return outputDir; }
        public void setOutputDir(String outputDir) { this.outputDir = outputDir; }
    }

    public static class DevUser {
        private String email = "";
        private String model = "DEBUG";

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
    }

    public static class Sftp {
        private boolean enabled;
        private String host = "";
        private int port = 22;
        private String username = "";
        private String password = "";
        private String remoteDir = "/";

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getHost() { return host; }
        public void setHost(String host) { this.host = host; }
        public int getPort() { return port; }
        public void setPort(int port) { this.port = port; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getRemoteDir() { return remoteDir; }
        public void setRemoteDir(String remoteDir) { this.remoteDir = remoteDir; }
    }

    public static class Mail {
        private boolean enabled;
        private String from = "icmtools@localhost";
        private String subject = "ICM Tools";
        private String body = "";

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getFrom() { return from; }
        public void setFrom(String from) { this.from = from; }
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        public String getBody() { return body; }
        public void setBody(String body) { this.body = body; }
    }
}
