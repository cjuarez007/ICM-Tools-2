package com.icmtools.periods.controllers;

import com.icmtools.shared.plantillacorreo.application.services.EnvioCorreoService;
import com.icmtools.shared.plantillacorreo.application.services.PlantillaCorreoService;
import com.icmtools.shared.plantillacorreo.domain.entities.PlantillaCorreo;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/diagnostics")
public class DatabaseConnectionController {

    private final EnvioCorreoService envioCorreoService;

    public DatabaseConnectionController(
            EnvioCorreoService envioCorreoService) {
        this.envioCorreoService = envioCorreoService;
    }

    @GetMapping("/database")
    public ResponseEntity<?> checkDatabaseConnection() {

        envioCorreoService.Enviar(26, null,null,"C:\\Users\\lpatricio\\Downloads\\FiltroArchivosKOF.xlsx",null,"femcoepprd");


        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "message", "Template not found"
                ));
    }
}