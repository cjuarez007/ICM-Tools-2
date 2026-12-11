package com.icmtools.backend.pgptosftp;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.bouncycastle.bcpg.CompressionAlgorithmTags;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.openpgp.PGPCompressedDataGenerator;
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPLiteralData;
import org.bouncycastle.openpgp.PGPLiteralDataGenerator;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPPublicKeyRingCollection;
import org.bouncycastle.openpgp.PGPUtil;
import org.bouncycastle.openpgp.operator.jcajce.JcaKeyFingerprintCalculator;
import org.bouncycastle.openpgp.operator.jcajce.JcePGPDataEncryptorBuilder;
import org.bouncycastle.openpgp.operator.jcajce.JcePublicKeyKeyEncryptionMethodGenerator;
import org.springframework.stereotype.Service;

@Service
public class PgpSftpService {
    private final PgpSftpTransport transport;
    private final PgpSftpSettingsFactory settingsFactory;

    public PgpSftpService(PgpSftpTransport transport, PgpSftpSettingsFactory settingsFactory) {
        this.transport = transport;
        this.settingsFactory = settingsFactory;
    }

    public boolean send(String name, List<String> headers, Iterable<? extends List<String>> rows,
            String model) throws IOException, PGPException {
       return send(name, headers, rows, settingsFactory.forModel(model));
    }

    /**
     * Writes UTF-8 CSV with a header and CRLF records, encrypts it as binary
     * OpenPGP, and publishes it as {@code name.csv.pgp}. Values must already be
     * formatted as strings by the calling module; null values become empty fields.
     */
    public boolean send(String name, List<String> headers, Iterable<? extends List<String>> rows,
            PgpSftpSettings settings) throws IOException, PGPException {
        validateName(name);
        Objects.requireNonNull(headers, "headers");
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(settings, "settings");
        if (headers.isEmpty() || headers.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("CSV headers must not be empty or null");
        }

        PGPPublicKey key = readEncryptionKey(settings.pgpPublicKey());
        try (TemporaryFile encrypted = new TemporaryFile()) {
            try (OutputStream output = Files.newOutputStream(encrypted.path)) {
                writeEncryptedCsv(output, key, headers, rows);
            }
         return transport.upload(encrypted.path, name + ".csv.pgp", settings);
        }
    }

    private static final class TemporaryFile implements AutoCloseable {
        private final Path path;

        TemporaryFile() throws IOException {
            path = Files.createTempFile("icm-pgp-", ".pgp");
        }

        @Override
        public void close() throws IOException {
            Files.deleteIfExists(path);
        }
    }

    private static void validateName(String name) {
        if (name == null || name.isBlank() || name.equals(".") || name.equals("..")
                || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0
                || name.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid file name");
        }
    }

    private static PGPPublicKey readEncryptionKey(byte[] bytes) throws IOException, PGPException {
        try (var input = PGPUtil.getDecoderStream(new ByteArrayInputStream(bytes))) {
            PGPPublicKeyRingCollection rings = new PGPPublicKeyRingCollection(input,
                    new JcaKeyFingerprintCalculator());
            for (PGPPublicKeyRing ring : rings) {
                Iterator<PGPPublicKey> keys = ring.getPublicKeys();
                while (keys.hasNext()) {
                    PGPPublicKey key = keys.next();
                    if (key.isEncryptionKey()) {
                        return key;
                    }
                }
            }
        }
        throw new IllegalArgumentException("No encryption key found in the PGP public key ring");
    }

    private static void writeEncryptedCsv(OutputStream output, PGPPublicKey key, List<String> headers,
            Iterable<? extends List<String>> rows) throws IOException, PGPException {
        PGPEncryptedDataGenerator encrypted = new PGPEncryptedDataGenerator(
                new JcePGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256)
                        .setWithIntegrityPacket(true).setSecureRandom(new SecureRandom()));
        encrypted.addMethod(new JcePublicKeyKeyEncryptionMethodGenerator(key));
        try (OutputStream encryptedStream = encrypted.open(output, new byte[65536])) {
            PGPCompressedDataGenerator compressed = new PGPCompressedDataGenerator(CompressionAlgorithmTags.ZIP);
            try (OutputStream compressedStream = compressed.open(encryptedStream)) {
                PGPLiteralDataGenerator literal = new PGPLiteralDataGenerator();
                try (OutputStream literalStream = literal.open(compressedStream, PGPLiteralData.BINARY,
                        "data.csv", Date.from(Instant.now()), new byte[65536]);
                        Writer writer = new OutputStreamWriter(literalStream, StandardCharsets.UTF_8);
                        CSVPrinter csv = new CSVPrinter(writer, CSVFormat.DEFAULT)) {
                    csv.printRecord(headers);
                    for (List<String> row : rows) {
                        if (row == null || row.size() != headers.size()) {
                            throw new IllegalArgumentException("CSV row does not match the header count");
                        }
                        csv.printRecord(row);
                    }
                }
            }
        }
    }
}
