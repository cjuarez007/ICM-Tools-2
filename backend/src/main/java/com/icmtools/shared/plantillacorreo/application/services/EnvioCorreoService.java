package com.icmtools.shared.plantillacorreo.application.services;

import com.icmtools.integrations.application.dto.IcmEmailAttachmentDto;
import com.icmtools.integrations.application.dto.IcmEmailRequestDto;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import com.icmtools.shared.plantillacorreo.domain.entities.PlantillaCorreo;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class EnvioCorreoService {

    private static final String MODELO_CORREO = "femcoepprd";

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


    public void Enviar(int id) {
        Enviar(id, null, null, null, null);
    }

    public void Enviar(int id, String model) {
        Enviar(id, null, null, null, null, model);
    }

    public void Enviar(int id, String destinatarios, String cc, String filePath, Map<String, String> parametros) {
        Enviar(id, destinatarios, cc, filePath, parametros, MODELO_CORREO);
    }

    public void Enviar(int id, String destinatarios, String cc, String filePath, Map<String, String> parametros,
            String model) {

        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("El modelo de correo es obligatorio.");
        }

        PlantillaCorreo plantilla = plantillaCorreoService
                .getById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "No existe la plantilla: " + id));

        String asunto = plantilla.getAsunto();
        String mensaje = plantilla.getMensaje()
                .replace("\n", "")
                .replace("\t", "");

        if (parametros != null && !parametros.isEmpty()) {
            for (Map.Entry<String, String> parametro : parametros.entrySet()) {
                asunto = asunto.replace(parametro.getKey(),parametro.getValue());
                mensaje = mensaje.replace(parametro.getKey(),parametro.getValue());
            }
        }

        List<String> destinatariosList =
                convertirListaCorreos(destinatarios);
        destinatariosList.addAll(convertirListaCorreos(plantilla.getDestinatarios()));

        List<String> ccList =
                convertirListaCorreos(cc);
        ccList.addAll(convertirListaCorreos(plantilla.getCc()));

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