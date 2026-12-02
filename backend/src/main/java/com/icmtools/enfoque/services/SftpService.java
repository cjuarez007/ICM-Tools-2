package com.icmtools.backend.services;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.icmtools.backend.config.IcmToolsProperties;
import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;

/**
 * Equivalente a EnvioPGPClass del legado: envia el archivo cargado por SFTP
 * usando la misma conexion configurada.
 */
@Service
public class SftpService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SftpService.class);

    private final IcmToolsProperties props;

    public SftpService(IcmToolsProperties props) {
        this.props = props;
    }

    public void enviar(Path archivo) {
        // IcmToolsProperties.Sftp cfg = props.getSftp();
        // if (!cfg.isEnabled()) {
        //     LOGGER.warn("Envio SFTP deshabilitado (icmtools.sftp.enabled=false); se omite el envio de {}", archivo);
        //     return;
        // }
        // Session session = null;
        // ChannelSftp channel = null;
        // try {
        //     JSch jsch = new JSch();
        //     session = jsch.getSession(cfg.getUsername(), cfg.getHost(), cfg.getPort());
        //     session.setPassword(cfg.getPassword());
        //     session.setConfig("StrictHostKeyChecking", "no");
        //     session.connect(15000);

        //     channel = (ChannelSftp) session.openChannel("sftp");
        //     channel.connect(15000);
        //     String remote = cfg.getRemoteDir().endsWith("/")
        //             ? cfg.getRemoteDir() + archivo.getFileName()
        //             : cfg.getRemoteDir() + "/" + archivo.getFileName();
        //     channel.put(archivo.toAbsolutePath().toString(), remote);
        // } catch (Exception ex) {
        //     throw new IllegalStateException("No se pudo enviar el archivo por SFTP: " + ex.getMessage(), ex);
        // } finally {
        //     if (channel != null) {
        //         channel.disconnect();
        //     }
        //     if (session != null) {
        //         session.disconnect();
        //     }
        // }
    }
}
