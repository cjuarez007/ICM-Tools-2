package com.icmtools.shared.file.application.importer;

import com.icmtools.security.shared.domain.enums.ApiErrorCode;
import com.icmtools.security.shared.domain.exceptions.ApplicationException;

public class FileImportException extends ApplicationException {

    public FileImportException(Throwable cause) {
        super(
                ApiErrorCode.FILE_IMPORT_ERROR,
                "Error durante la importación.",
                "No se pudo completar el proceso de importación."
        );

        initCause(cause);
    }
}