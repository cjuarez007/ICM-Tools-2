package com.icmtools.backend.appcode;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import javax.sql.DataSource;

import com.icmtools.backend.config.PostgresConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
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

    private DataSource dataSource;
    private String archivoAdjunto;
    private String cc;
    private Map<String, String> parametros;
    private String destinatarios;

    public PlantillaCorreo() {
    }

    @Autowired
    void configurarConexion(PostgresConnectionFactory connectionFactory) {
        this.dataSource = connectionFactory.createDataSource();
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
     * Consulta la plantilla y prepara el correo para su envio.
     *
     * @param id identificador de la plantilla
     * @throws SQLException si falla la consulta
     * @throws NoSuchElementException si no existe la plantilla
     * @throws IllegalStateException si la instancia no fue configurada por Spring
     * @throws UnsupportedOperationException mientras el servicio de correo no este integrado
     */
    public void enviar(int id) throws SQLException {
        if (dataSource == null) {
            throw new IllegalStateException("PlantillaCorreo debe obtenerse desde el contexto de Spring");
        }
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
        List<String> destinatariosList = Arrays.asList(destinatariosFinal.split(";", -1));
        List<String> ccList = ccFinal.isEmpty() ? List.of() : Arrays.asList(ccFinal.split(";", -1));
        enviarCorreoTemporal(destinatariosList, ccList, asunto, mensaje, "femcoepprd", archivoAdjunto);
    }

    private String prefijo(String valor) {
        return valor == null || valor.isEmpty() ? "" : valor + ";";
    }

    private String texto(String valor) {
        return valor == null ? "" : valor;
    }

    /**
     * Punto de integracion temporal; no envia correos.
     */
    void enviarCorreoTemporal(List<String> destinatariosList, List<String> ccList, String asunto,
            String mensaje, String modelo, String archivoAdjunto) {
        throw new UnsupportedOperationException("El servicio de envio de correos aun no esta disponible");
    }
}
