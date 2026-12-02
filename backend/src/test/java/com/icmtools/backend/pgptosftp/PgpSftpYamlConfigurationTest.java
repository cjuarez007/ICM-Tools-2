package com.icmtools.backend.pgptosftp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

class PgpSftpYamlConfigurationTest {
    @Test
    void loadsAllModelConfigurationsWithOverriddenKeys() throws Exception {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("Key_PGP_alter.PGP_PUBLIC_KEY_Base64", encoded("pgp-alter"));
        environment.setProperty("Key_PGP.PGP_PUBLIC_KEY_Base64", encoded("pgp-prd"));
        for (String stage : new String[] {"qa", "dev", "prd"}) {
            environment.setProperty("Key_SSH_" + stage + ".SSH_PEM_Base64",
                    encoded("ssh-" + stage));
        }
        for (PropertySource<?> source : new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"))) {
            environment.getPropertySources().addLast(source);
        }

        PgpSftpSettingsFactory factory = new PgpSftpSettingsFactory(environment);
        for (String stage : new String[] {"qa", "dev", "prd"}) {
            for (String name : new String[] {"femco", "femcoep", "femcovs", "femcocomp"}) {
                String model = name + stage;
                PgpSftpSettings settings = factory.forModel(model);
                assertEquals("ftp.cloud.varicent.com", settings.host());
                assertEquals(22, settings.port());
                assertEquals(model, settings.username());
                assertEquals("/Data", settings.remoteDirectory());
                assertEquals("ssh-" + stage, settings.sshPrivateKey());
                assertArrayEquals((stage.equals("prd") ? "pgp-prd" : "pgp-alter")
                        .getBytes(StandardCharsets.UTF_8), settings.pgpPublicKey());
            }
        }
        assertEquals("femcovsdev", environment.getProperty("SFTPConfig_DEBUG.Username"));
    }

    private static String encoded(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
