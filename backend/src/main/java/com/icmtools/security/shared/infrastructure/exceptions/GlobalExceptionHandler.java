package com.icmtools.security.shared.infrastructure.exceptions;

import com.icmtools.security.shared.application.dto.ApiErrorResponse;
import com.icmtools.security.shared.domain.exceptions.ApplicationException;
import com.icmtools.security.shared.domain.enums.ApiErrorCode;
import com.icmtools.shared.file.application.importer.FileImportException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ApiErrorResponse> handleApplicationException(
            ApplicationException ex) {

        if (ex instanceof FileImportException) {

        // log.error("Error original durante la importación:", ex.getCause());
        }

        ApiErrorCode code = ex.getCode();

        ApiErrorResponse response = new ApiErrorResponse(
                code.name(),
                code.getTitle(),
                ex.getPrimaryMessage(),
                ex.getSecondaryMessage(),
                code.getType()
        );

        return ResponseEntity
                .status(code.getStatus())
                .body(response);
    }
}