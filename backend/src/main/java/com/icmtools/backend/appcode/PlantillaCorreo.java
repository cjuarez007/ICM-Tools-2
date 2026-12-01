package com.icmtools.backend.appcode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import javax.sql.DataSource;

import com.icmtools.backend.config.PostgresConnectionFactory;
import com.icmtools.integrations.application.dto.IcmEmailRequestDto;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * Prepara los datos de un correo a partir de una plantilla de PostgreSQL.
 */
@Component
@Lazy
@Scope("prototype")
public class PlantillaCorreo {

    private final DataSource dataSource;
    private final RestIcmClient icmClient;
    private String archivoAdjunto;
    private String cc;
    private Map<String, String> parametros;
    private String destinatarios;

    public PlantillaCorreo(PostgresConnectionFactory connectionFactory, RestIcmClient icmClient) {
        this.dataSource = connectionFactory.createDataSource();
        this.icmClient = icmClient;
    }

    public String getArchivoAdjunto() {
        return archivoAdjunto;
    }

    public void setArchivoAdjunto(String archivoAdjunto) {
        this.archivoAdjunto = archivoAdjunto;
    }

    public String getCc() {
        return cc;
    }

    public void setCc(String cc) {
        this.cc = cc;
    }

    public Map<String, String> getParametros() {
        return parametros;
    }

    public void setParametros(Map<String, String> parametros) {
        this.parametros = parametros;
    }

    public String getDestinatarios() {
        return destinatarios;
    }

    public void setDestinatarios(String destinatarios) {
        this.destinatarios = destinatarios;
    }

    /**
     * Consulta la plantilla y envia el correo mediante ICM.
     *
     * @param id identificador de la plantilla
     * @throws SQLException si falla la consulta
     * @throws NoSuchElementException si no existe la plantilla
     * @throws IOException si no se puede leer el archivo adjunto
     */
    public void enviar(int id) throws SQLException, IOException {
        String destinatariosPlantilla;
        String ccPlantilla;
        String asunto;
        String mensaje;
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT * FROM \"PlantillaCorreo\"(?)")) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new NoSuchElementException("No se encontro la plantilla de correo: " + id);
                }
                destinatariosPlantilla = result.getString("Destinatarios");
                ccPlantilla = result.getString("CC");
                asunto = result.getString("Asunto");
                mensaje = result.getString("Mensaje").replace("\n", "").replace("\t", "");
            }
        }

        String destinatariosFinal = prefijo(destinatarios) + texto(destinatariosPlantilla);
        String ccFinal = prefijo(cc) + texto(ccPlantilla);
        if (parametros != null) {
            for (Map.Entry<String, String> parametro : parametros.entrySet()) {
                asunto = asunto.replace(parametro.getKey(), parametro.getValue());
                mensaje = mensaje.replace(parametro.getKey(), parametro.getValue());
            }
        }
        List<IcmEmailRequestDto.Attachment> adjuntos = List.of();
        if (archivoAdjunto != null && !archivoAdjunto.isBlank()) {
            Path archivo = Path.of(archivoAdjunto);
            adjuntos = List.of(new IcmEmailRequestDto.Attachment(archivo.getFileName().toString(),
                    Base64.getEncoder().encodeToString(Files.readAllBytes(archivo))));
        }
        icmClient.sendMail(new IcmEmailRequestDto(direcciones(destinatariosFinal), direcciones(ccFinal),
                asunto, mensaje, adjuntos, true), "femcoepdev");
    }

    private String prefijo(String valor) {
        return valor == null || valor.isEmpty() ? "" : valor + ";";
    }

    private String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private List<String> direcciones(String valor) {
        return Arrays.stream(valor.split(";")).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }
}
