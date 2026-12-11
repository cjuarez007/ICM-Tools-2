package com.icmtools.shared.file.infrastructure.config;


import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import com.icmtools.uploads.mttventrada.infrastructure.config.MTTVEntradaFile;

@Component
public class FileOperationRegistry {

    private final Map<String, FileOperationConfig> operations;

    public FileOperationRegistry(MTTVEntradaFile mttvEntradaFile) {
        this.operations = Map.of(
                "mttventrada",// Es el nombre de la pantalla también es lo que se envia desde la url, funciona de identificador para obtener las propiedades
                new FileOperationConfig(
                        "MTTVEntrada", //directorio, donde se guarda el archivo a subir de la carpeta UploadFiles
                        mttvEntradaFile.getConfig() //configuraciones obtenidas del archivo de cada pantalla, ejemplo MTTVEntradaFile
                )
        );
    }

    public FileOperationConfig get(String operation) {FileOperationConfig config = operations.get(operation);

        if (config == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Operación no válida."
            );
        }

        return config;
    }
}