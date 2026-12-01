package com.icmtools.backend.services;

import java.io.File;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.icmtools.backend.config.IcmToolsProperties;

import jakarta.mail.internet.MimeMessage;

/**
 * Equivalente a PlantillaCorreo del legado: envia el correo de confirmacion
 * con el Excel adjunto al usuario que realizo la carga.
 */
@Service
public class MailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MailService.class);

    private final IcmToolsProperties props;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    public MailService(IcmToolsProperties props, ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.props = props;
        this.mailSenderProvider = mailSenderProvider;
    }

    public void enviar(String destinatario, String archivoAdjunto) {
        if (!props.getMail().isEnabled()) {
            LOGGER.warn("Envio de correo deshabilitado (icmtools.mail.enabled=false); se omite el correo a {}", destinatario);
            return;
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("No hay un servidor de correo configurado (spring.mail.*).");
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setFrom(props.getMail().getFrom());
            String adicional = props.getMail().getTo();
            if (adicional != null && !adicional.isBlank()) {
                helper.setTo(new String[] { destinatario, adicional });
            } else {
                helper.setTo(destinatario);
            }
            helper.setSubject(props.getMail().getSubject());
            helper.setText(props.getMail().getBody());
            if (archivoAdjunto != null && !archivoAdjunto.isBlank()) {
                File attachment = new File(archivoAdjunto);
                helper.addAttachment(attachment.getName(), attachment);
            }
            sender.send(message);
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo enviar el correo de confirmacion: " + ex.getMessage(), ex);
        }
    }

    public void notificarError(String pantalla, Exception error) {
        if (!props.getMail().isEnabled()) {
            return;
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false);
            helper.setFrom(props.getMail().getFrom());
            helper.setTo(props.getMail().getFrom());
            helper.setSubject("ICM Tools - Error en " + pantalla);
            helper.setText(String.valueOf(error.getMessage()));
            sender.send(message);
        } catch (Exception ex) {
            LOGGER.error("No se pudo enviar la notificacion de error: {}", ex.getMessage());
        }
    }
}
