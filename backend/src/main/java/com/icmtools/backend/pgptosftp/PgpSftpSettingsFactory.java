package com.icmtools.backend.pgptosftp;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class PgpSftpSettingsFactory {
    private final Environment environment;

    public PgpSftpSettingsFactory(Environment environment) {
        this.environment = environment;
    }

    public PgpSftpSettings forModel(String model) {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("El modelo no puede estar vacio");
        }

        String sshSection;
        if (model.endsWith("qa")) {
            sshSection = "Key_SSH_qa";
        } else if (model.endsWith("dev")) {
            sshSection = "Key_SSH_dev";
        } else if (model.endsWith("prd")) {
            sshSection = "Key_SSH_prd";
        } else {
            throw new IllegalArgumentException("El modelo debe terminar en qa, dev o prd");
        }

        String prefix = "SFTPConfig_" + model + ".";
        String pgpSection = model.endsWith("prd") ? "Key_PGP" : "Key_PGP_alter";
        String portProperty = prefix + "Port";
        int port;
        try {
            port = Integer.parseInt(required(portProperty));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Puerto SFTP invalido en " + portProperty, ex);
        }
        return new PgpSftpSettings(
                required(prefix + "Host"), port, required(prefix + "Username"), required(prefix + "RemotePath"),
                new String(decode(sshSection + ".SSH_PEM_Base64"), StandardCharsets.UTF_8),
                decode(pgpSection + ".PGP_PUBLIC_KEY_Base64"));
    }

    private String required(String name) {
        String value = environment.getProperty(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Falta configurar " + name);
        }
        return value;
    }

    private byte[] decode(String name) {
        try {
            return Base64.getDecoder().decode(required(name).replaceAll("[ \\t\\r\\n]", ""));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Base64 invalido en " + name, ex);
        }
    }
}
