package com.icmtools.backend.services;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.icmtools.backend.config.IcmToolsProperties;

/**
 * Equivalente a SharedController.GetMessage del legado: obtiene el mensaje
 * configurado por pantalla y clave, aplicando los parametros {0}, {1}, ...
 */
@Service
public class MessageService {

    private final IcmToolsProperties props;

    public MessageService(IcmToolsProperties props) {
        this.props = props;
    }

    public String getMessage(String pantalla, String clave, Object... args) {
        String template = find(pantalla, clave);
        if (template == null) {
            return clave;
        }
        if (args == null || args.length == 0) {
            return template;
        }
        return MessageFormat.format(template, args);
    }

    private String find(String pantalla, String clave) {
        for (Map.Entry<String, Map<String, String>> screen : props.getMessages().entrySet()) {
            if (!screen.getKey().toLowerCase(Locale.ROOT).equals(pantalla.toLowerCase(Locale.ROOT))) {
                continue;
            }
            for (Map.Entry<String, String> message : screen.getValue().entrySet()) {
                if (message.getKey().toLowerCase(Locale.ROOT).equals(clave.toLowerCase(Locale.ROOT))) {
                    return message.getValue();
                }
            }
        }
        return null;
    }
}
