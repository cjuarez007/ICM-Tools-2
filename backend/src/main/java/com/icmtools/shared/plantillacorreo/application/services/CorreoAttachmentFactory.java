package com.icmtools.shared.plantillacorreo.application.services;

import com.icmtools.integrations.icm.application.dto.IcmEmailAttachmentDto;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.List;

@Component
public class CorreoAttachmentFactory {

    public List<IcmEmailAttachmentDto> crear(String filePath) {

        if (filePath == null || filePath.isBlank()) {
            return List.of();
        }

        Path path = Paths.get(filePath);

        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new IllegalArgumentException(
                    "El archivo adjunto no existe: " + filePath);
        }

        try {
            byte[] bytes = Files.readAllBytes(path);

            String base64 = Base64.getEncoder()
                    .encodeToString(bytes);

            String fileName = path.getFileName().toString();

            return List.of(
                    new IcmEmailAttachmentDto(fileName, base64)
            );

        } catch (IOException ex) {
            throw new UncheckedIOException(
                    "Error al leer el archivo adjunto: " + filePath,
                    ex
            );
        }
    }
}