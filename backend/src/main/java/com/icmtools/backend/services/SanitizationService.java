package com.icmtools.backend.services;

import org.springframework.stereotype.Service;

/**
 * Equivalente a la clase Sanitizacion del legado: limpia texto de entrada
 * removiendo etiquetas HTML, caracteres de control y caracteres peligrosos.
 */
@Service
public class SanitizationService {

    public String texto(String value) {
        if (value == null) {
            return null;
        }
        String clean = value
                .replaceAll("<[^>]*>", "")
                .replaceAll("[\\p{Cntrl}]", "")
                .replaceAll("[<>\"'`;\\\\]", "")
                .trim();
        return clean;
    }
}
