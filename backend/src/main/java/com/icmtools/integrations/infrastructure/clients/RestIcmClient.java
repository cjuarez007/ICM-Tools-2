package com.icmtools.integrations.infrastructure.clients;

import com.icmtools.integrations.application.dto.IcmEmailRequestDto;
import com.icmtools.integrations.application.dto.IcmQueryRequestDto;
import com.icmtools.integrations.application.dto.IcmQueryResponseDto;
import com.icmtools.integrations.infrastructure.config.IcmProperties;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class RestIcmClient {

    private final RestClient restClient;
    private final IcmProperties properties;

    public RestIcmClient(
            @Qualifier("icmRestClient") RestClient restClient,
            IcmProperties properties) {

        this.restClient = restClient;
        this.properties = properties;
    }

    public IcmQueryResponseDto query(
            IcmQueryRequestDto payload,
            String model) {

        try {

            IcmQueryResponseDto response = restClient
                    .post()
                    .uri("/rpc/querytool")
                    .header("Model", model)
                    .headers(headers ->
                            headers.setBearerAuth(properties.token()))
                    .body(payload)
                    .retrieve()
                    .body(IcmQueryResponseDto.class);

            return response;

        } catch (HttpMessageNotReadableException ex) {

            throw new RuntimeException(
                    "La respuesta de ICM no tiene el formato esperado.", ex);

        } catch (RestClientException ex) {

            throw new RuntimeException(
                    "No se pudo realizar la consulta a ICM.", ex);
        }
    }

    /**
     * Envía un correo mediante la API de ICM.
     *
     * @param payload Información del correo: destinatarios, copias,
     *                asunto, cuerpo y archivos adjuntos.
     * @param model Modelo de ICM utilizado para realizar el envío.
     */
    public void sendMail(
            IcmEmailRequestDto payload,
            String model) {

        try {

            restClient
                    .post()
                    .uri("/admin/tsapi/sendMail")
                    .header("Model", model)
                    .headers(headers ->
                            headers.setBearerAuth(properties.token()))
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity(); //no intenta leer el body puesto que la api de icm no regresauno como tal en el correo

        } catch (RestClientException ex) {

            throw new RuntimeException(
                    "Error al realizar el envío de correo mediante ICM.", ex);
        }
    }
}