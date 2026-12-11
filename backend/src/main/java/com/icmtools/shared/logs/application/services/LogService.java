package com.icmtools.shared.logs.application.services;

import com.icmtools.security.domain.entities.User;
import com.icmtools.shared.logs.infrastructure.ApplicationLogRepository;
import org.springframework.stereotype.Service;


import com.icmtools.shared.logs.infrastructure.ActivityLogRepository;

@Service
public class LogService {

    private final ActivityLogRepository activityLogRepository;
    private final ApplicationLogRepository applicationLogRepository;


    public LogService(ActivityLogRepository activityLogRepository,
                      ApplicationLogRepository applicationLogRepository) {
        this.activityLogRepository = activityLogRepository;
        this.applicationLogRepository = applicationLogRepository;

    }

    /**
     * Registra una actividad del sistema, asociándola al usuario autenticado
     * cuando existe o utilizando los datos predeterminados cuando no existe.
     *
     * @param user usuario autenticado que realiza la actividad; puede ser null
     * @param moduleName nombre del módulo
     * @param eventType tipo de evento
     * @param description descripción de la actividad
     * @param host dirección IP desde donde se realiza la solicitud
     */
    public void insertLog(
            User user,
            String moduleName,
            String eventType,
            String description,
            String host) {

        if (user == null) {
            noSessionInsertLog(moduleName, eventType, description);
            return;
        }

        insertActivityLog(
                user.email(),
                user.model(),
                moduleName,
                eventType,
                description,
                host
        );
    }

    /**
     * Registra una actividad asociada a un usuario.
     *
     * @param email correo electrónico del usuario
     * @param model modelo al que pertenece el usuario
     * @param moduleName nombre del módulo
     * @param eventType tipo de evento
     * @param description descripción de la actividad
     * @param host dirección IP desde donde se realiza la solicitud
     */
    private void insertActivityLog(
            String email,
            String model,
            String moduleName,
            String eventType,
            String description,
            String host) {

        activityLogRepository.insert(
                email,
                model,
                moduleName,
                eventType,
                description,
                host
        );
    }

    /**
     * Registra una actividad ejecutada sin un usuario autenticado,
     * utilizando los datos predeterminados del sistema.
     *
     * @param moduleName nombre del módulo
     * @param eventType tipo de evento
     * @param description descripción de la actividad
     */
    public void noSessionInsertLog(
            String moduleName,
            String eventType,
            String description) {

        insertActivityLog(
                "ICMTools",
                "FEMCOEPPRD",
                moduleName,
                eventType,
                description,
                "0.0.0.0"
        );
    }

    /**
     * Registra un evento relacionado con la ejecución de la aplicación.
     *
     * @param moduleName nombre del módulo
     * @param event tipo de evento
     * @param type tipo de registro
     * @param description descripción del evento
     */
    public void insertApplicationLog(
            String moduleName,
            String event,
            String type,
            String description) {

        applicationLogRepository.insert(
                moduleName,
                event,
                type,
                description
        );
    }
}