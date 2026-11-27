package com.icmtools.backend.pgptosftp;

import java.util.Objects;

/**
 * Connection settings for one destination. Key contents must be supplied by the
 * caller from external configuration, not stored in the repository.
 */
public final class PgpSftpSettings {
    private final String host;
    private final int port;
    private final String username;
    private final String remoteDirectory;
    private final String sshPrivateKey;
    private final byte[] pgpPublicKey;

    public PgpSftpSettings(String host, int port, String username, String remoteDirectory,
            String sshPrivateKey, byte[] pgpPublicKey) {
        this.host = requireText(host, "host");
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid SFTP port");
        }
        this.port = port;
        this.username = requireText(username, "username");
        this.remoteDirectory = requireText(remoteDirectory, "remoteDirectory");
        this.sshPrivateKey = requireText(sshPrivateKey, "sshPrivateKey");
        this.pgpPublicKey = Objects.requireNonNull(pgpPublicKey, "pgpPublicKey").clone();
        if (this.pgpPublicKey.length == 0) {
            throw new IllegalArgumentException("PGP public key must not be empty");
        }
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be empty");
        }
        return value;
    }

    String host() { return host; }
    int port() { return port; }
    String username() { return username; }
    String remoteDirectory() { return remoteDirectory; }
    String sshPrivateKey() { return sshPrivateKey; }
    byte[] pgpPublicKey() { return pgpPublicKey.clone(); }
}
