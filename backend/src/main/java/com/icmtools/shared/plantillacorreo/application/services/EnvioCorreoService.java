package com.icmtools.shared.plantillacorreo.application.services;

import com.icmtools.integrations.icm.application.dto.IcmEmailAttachmentDto;
import com.icmtools.integrations.icm.application.dto.IcmEmailRequestDto;
import com.icmtools.integrations.icm.infrastructure.clients.RestIcmClient;
import com.icmtools.shared.plantillacorreo.domain.entities.PlantillaCorreo;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class EnvioCorreoService {

    private final PlantillaCorreoService plantillaCorreoService;
    private final RestIcmClient restIcmClient;
    private final CorreoAttachmentFactory attachmentFactory;

    public EnvioCorreoService(
            PlantillaCorreoService plantillaCorreoService,
            CorreoAttachmentFactory attachmentFactory,
            RestIcmClient restIcmClient) {

        this.plantillaCorreoService = plantillaCorreoService;
        this.attachmentFactory = attachmentFactory;
        this.restIcmClient = restIcmClient;
    }


    public void Enviar(int id ,String model) {
        Enviar(id, null, null, null,null,model);
    }

    public void Enviar(int id, String destinatarios, String cc, String filePath, Map<String, String> parametros, String model) {

        PlantillaCorreo plantilla = plantillaCorreoService
                .getById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "No existe la plantilla: " + id));

        String destinatariosParametro =(destinatarios != null && !destinatarios.isBlank()) ? destinatarios + ";" : "";

        String ccParametro =(cc != null && !cc.isBlank()) ? cc + ";" : "";

        String destinatariosFinal = destinatariosParametro + plantilla.destinatarios();
        String ccFinal = ccParametro + plantilla.cc();
        String asunto = plantilla.asunto();
        String mensaje = plantilla.mensaje()
                .replace("\n", "")
                .replace("\t", "");

        if (parametros != null && !parametros.isEmpty()) {
            for (Map.Entry<String, String> parametro : parametros.entrySet()) {
                asunto = asunto.replace(parametro.getKey(),parametro.getValue());
                mensaje = mensaje.replace(parametro.getKey(),parametro.getValue());
            }
        }

        List<String> destinatariosList =
                convertirListaCorreos(destinatariosFinal);

        List<String> ccList =
                convertirListaCorreos(ccFinal);

        List<IcmEmailAttachmentDto> attachments =
                attachmentFactory.crear(filePath);

        IcmEmailRequestDto payload = new IcmEmailRequestDto(
                destinatariosList,
                ccList,
                List.of(),  // BCC
                asunto,
                mensaje,
                attachments,  // Attachments
                true        // useHtml
        );

        restIcmClient.sendMail(payload, model);
    }



    private List<String> convertirListaCorreos(String correos) {
        if (correos == null || correos.isBlank()) {
            return new ArrayList<>();
        }

        return Arrays.stream(correos.split(";"))
                .map(correo -> correo.trim())
                .filter(correo -> !correo.isEmpty())
                .collect(Collectors.toList());
    }
}