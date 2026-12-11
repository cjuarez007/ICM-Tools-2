package com.icmtools.backend.pgptosftp;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

import net.schmizz.sshj.SSHClient;
import net.schmizz.sshj.sftp.SFTPClient;
import net.schmizz.sshj.transport.verification.PromiscuousVerifier;
import net.schmizz.sshj.userauth.keyprovider.KeyProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PgpSftpTransport {
    private static final Logger logger = LoggerFactory.getLogger(PgpSftpTransport.class);

    boolean  upload(Path localFile, String fileName, PgpSftpSettings settings) throws IOException {
        boolean success = true;

        String directory = settings.remoteDirectory();
        String prefix = directory.endsWith("/") ? directory : directory + "/";
        String temporary = prefix + fileName + "." + UUID.randomUUID() + ".tmp";
        String target = prefix + fileName;
        try (SSHClient ssh = new SSHClient()) {
            logger.warn("La identidad del servidor SFTP no se verifica: {}", settings.host());
            ssh.addHostKeyVerifier(new PromiscuousVerifier());
            ssh.connect(settings.host(), settings.port());
            KeyProvider key = ssh.loadKeys(settings.sshPrivateKey(), null, null);
            ssh.authPublickey(settings.username(), key);
            try (SFTPClient sftp = ssh.newSFTPClient()) {
                sftp.put(localFile.toString(), temporary);
                if (sftp.statExistence(target) != null) {
                    sftp.rm(target);
                }
                sftp.rename(temporary, target);
            }
        } catch (IOException e) {
            success = false;
        }

        return success;
    }

}
