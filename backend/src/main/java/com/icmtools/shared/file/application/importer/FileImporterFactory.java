package com.icmtools.shared.file.application.importer;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class FileImporterFactory {

    private final Map<String, FileImporter> importers;

    public FileImporterFactory(List<FileImporter> importers) {
        this.importers = importers.stream()
                .collect(Collectors.toMap(
                        FileImporter::getOperation,
                        Function.identity()
                ));
    }

    public FileImporter getImporter(String operation) {

        FileImporter importer = importers.get(operation);

        if (importer == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No existe un importador para esta operación."
            );
        }

        return importer;
    }
}