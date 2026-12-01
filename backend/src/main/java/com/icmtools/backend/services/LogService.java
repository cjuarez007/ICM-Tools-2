package com.icmtools.backend.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.icmtools.backend.models.LogEntry;
import com.icmtools.backend.repositories.LogEntryRepository;

/**
 * Equivalente a la clase Log del legado: guarda los registros en la tabla
 * de base de datos y notifica errores.
 */
@Service
public class LogService {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogService.class);

    private final LogEntryRepository repository;
    private final MailService mailService;

    public LogService(LogEntryRepository repository, MailService mailService) {
        this.repository = repository;
        this.mailService = mailService;
    }

    public void insertLog(String pantalla, String metodo, String mensaje) {
        insertLog(pantalla, metodo, mensaje, null);
    }

    public void insertLog(String pantalla, String metodo, String mensaje, String usuario) {
        try {
            repository.save(new LogEntry(pantalla, metodo, mensaje, usuario));
        } catch (Exception ex) {
            LOGGER.error("No se pudo guardar el log en la base de datos: {}", ex.getMessage());
        }
    }

    public void notificacionError(Exception ex, String pantalla) {
        LOGGER.error("Error en la pantalla {}", pantalla, ex);
        mailService.notificarError(pantalla, ex);
    }
}
