package com.icmtools.integrations.pgp.application.services;

import com.icmtools.backend.pgptosftp.PgpSftpService;
import com.icmtools.integrations.pgp.application.dto.EnvioPGPResponseDto;
import com.icmtools.integrations.pgp.application.dto.QueryResultDto;
import com.icmtools.integrations.pgp.infrastructure.EnvioPGPRepository;
import com.icmtools.integrations.pgp.infrastructure.config.OperationConfig;
import com.icmtools.integrations.pgp.infrastructure.config.OperationRegistry;
import com.icmtools.integrations.pgp.infrastructure.QueryRepository;
import com.icmtools.security.domain.entities.User;
import org.springframework.stereotype.Service;

@Service
public class EnvioPGPService {

    private final OperationRegistry operationRegistry;
    private final QueryRepository queryRepository;
    private final PgpSftpService pgpSftpService;
    private final EnvioPGPRepository envioPGPRepository;

    public EnvioPGPService(
            OperationRegistry operationRegistry,
            QueryRepository queryRepository,
            PgpSftpService pgpSftpService,
            EnvioPGPRepository envioPGPRepository
    ) {
        this.operationRegistry = operationRegistry;
        this.queryRepository = queryRepository;
        this.pgpSftpService = pgpSftpService;
        this.envioPGPRepository=envioPGPRepository;
    }

    public EnvioPGPResponseDto envioSFTP(String pantalla, String model) {

        String mensaje = "OK";
        int registros = 0;

        try {
            OperationConfig config = operationRegistry.get(pantalla);

            QueryResultDto result = queryRepository.execute(
                    config.consultaSql()
            );

            registros = result.getRecordCount();

            if (registros > 0) {

                if (!pgpSftpService.send(
                        config.archivo(),
                        result.headers(),
                        result.rows(),
                        model
                )) {
                    mensaje = "Archivo No Enviado";
                }

            } else {
                mensaje = "Sin Registros";
            }

        } catch (Exception ex) {
            mensaje = ex.getMessage();
        }

        return new EnvioPGPResponseDto(mensaje, registros);
    }

    public void envio(String pantalla, User user){

        OperationConfig config = operationRegistry.get(pantalla);

        EnvioPGPResponseDto envio= envioSFTP(pantalla, user.model());
        boolean enviado = envio.mensaje().equals("OK");

        envioPGPRepository.registrarEnvio(config.archivo(), user.model(), user.email(), envio.registros(), enviado,envio.mensaje());

    }
}