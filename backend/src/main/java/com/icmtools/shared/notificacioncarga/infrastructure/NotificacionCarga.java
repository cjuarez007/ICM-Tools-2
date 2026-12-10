package com.icmtools.shared.notificacioncarga.infrastructure;

import java.util.Map;
import java.sql.SQLException;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.shared.plantillacorreo.application.services.EnvioCorreoService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Envia al usuario de la sesion el correo de notificacion de una carga de incentivo.
 * Un fallo en el envio no interrumpe la carga; solo queda registrado en el log.
 */
@Component
public class NotificacionCarga {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificacionCarga.class);
    private static final String PARAMETRO_INCENTIVO = "@NombreIncentivo";

    public enum TipoCarga {
        COMPLETA(25),
        PARCIAL(26);

        private final int plantillaId;

        TipoCarga(int plantillaId) {
            this.plantillaId = plantillaId;
        }

        public int getPlantillaId() {
            return plantillaId;
        }
    }

    private final EnvioCorreoService envioCorreoService;
    private final Log log;

    public NotificacionCarga(EnvioCorreoService envioCorreoService, @Lazy Log log) {
        this.envioCorreoService = envioCorreoService;
        this.log = log;
    }

    public void enviar(TipoCarga tipoCarga, String nombreIncentivo) {
        try {
            if (tipoCarga == null) {
                throw new IllegalArgumentException("El tipo de carga es obligatorio.");
            }
            User user = usuarioSesion();
            if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
                throw new IllegalStateException("No hay usuario de sesion con correo.");
            }
            envioCorreoService.Enviar(tipoCarga.getPlantillaId(), user.getEmail(), null, null,
                    Map.of(PARAMETRO_INCENTIVO, nombreIncentivo == null ? "" : nombreIncentivo));
        } catch (Exception ex) {
            Throwable causa = NestedExceptionUtils.getMostSpecificCause(ex);
            String descripcion = "No se pudo enviar la notificacion de carga " + tipoCarga
                    + " de " + nombreIncentivo + ": " + ex.getMessage();
            if (causa != ex) {
                descripcion += " Causa: " + causa.getClass().getSimpleName() + ": " + causa.getMessage();
            }
            try {
                log.insertApplicationLog(nombreIncentivo, "EnvioCorreo", "Error", descripcion);
            } catch (SQLException | RuntimeException logError) {
                LOGGER.error("No se pudo registrar en PostgreSQL el error de notificacion de carga.", logError);
                LOGGER.warn(descripcion, ex);
            }
        }
    }

    private static User usuarioSesion() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpSession session = attributes.getRequest().getSession(false);
        Object value = session == null ? null : session.getAttribute("User");
        return value instanceof User user ? user : null;
    }

}
