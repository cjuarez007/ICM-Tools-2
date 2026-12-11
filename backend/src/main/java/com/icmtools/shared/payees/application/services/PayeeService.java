    package com.icmtools.shared.payees.application.services;

    import com.icmtools.integrations.icm.application.dto.IcmQueryRequestDto;
    import com.icmtools.integrations.icm.application.dto.IcmQueryResponseDto;
    import com.icmtools.integrations.icm.application.mappers.IcmQueryMapper;
    import com.icmtools.integrations.icm.infrastructure.clients.RestIcmClient;
    import com.icmtools.shared.payees.application.dto.PayeeDto;

    import org.springframework.stereotype.Service;

    import java.util.Optional;

    @Service
    public class PayeeService {

        private final RestIcmClient icmClient;

        public PayeeService(RestIcmClient icmClient) {
            this.icmClient = icmClient;
        }

        public Optional<String> getPayeeByUserEmail(
                String email,
                String model) {

            String query = """
                    SELECT "PayeeID_"
                    FROM "Payee_"
                    WHERE LOWER("Email_") = '%s'
                    LIMIT 1
                    """.formatted(email.toLowerCase());

            var request = new IcmQueryRequestDto(
                    query,
                    0,
                    1
            );

            var response = icmClient.query(request, model);

            return IcmQueryMapper.mapResponse(
                            response,
                            PayeeDto.class
                    ).stream()
                    .findFirst()
                    .map(PayeeDto::PayeeID_);
        }

        public boolean validate_Payee_byUserEmailAndModel(
                String userEmail,
                String model) {

            String safeEmail = userEmail.replace("'", "''");

            String queryString = """
                SELECT 1
                FROM "Payee_"
                WHERE UPPER("Email_") = UPPER('%s')
                LIMIT 1
                """.formatted(safeEmail);

            IcmQueryRequestDto request = new IcmQueryRequestDto(
                    queryString,
                    0,
                    1
            );

            IcmQueryResponseDto response = icmClient.query(request, model);

            return response.data() != null
                    && !response.data().isEmpty();
        }
    }