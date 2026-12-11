package com.icmtools.integrations.pgp.infrastructure.config;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class OperationRegistry {

    private final Map<String, OperationConfig> operations;

    public OperationRegistry() {
        this.operations = Map.of(
                "prueba",
                new OperationConfig(
                        "ICMTools-Prueba",
                        "SELECT * FROM \"ICMToolsScreens\";"
                ),

                "mttventrada",
                new OperationConfig(
                        "MultiTiendaVariable-Entrada",
                        """
                        SELECT "CASOTABULADOR", "CRPLAZA_A", "CRTIENDA_A", "TDA_A", "CRPLAZA_B", "CRTIENDA_B", "TDA_B", "BEGDA", "ENDDA", "LGART", "IDS", "DateInsert" FROM "FEMCOEPSAP_VALIDACION_VARIABLE" WHERE "IDS" = 1;
                        """
                )
        );
    }

    public OperationConfig get(String operation) {
        OperationConfig config = operations.get(operation);

        if (config == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Operación no válida."
            );
        }

        return config;
    }
}