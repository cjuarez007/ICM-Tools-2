package com.icmtools.security.shared.domain.exceptions;

import com.icmtools.security.shared.domain.enums.ApiErrorCode;

public class ApplicationException extends RuntimeException {

    private final ApiErrorCode code;
    private final String primaryMessage;
    private final String secondaryMessage;

    public ApplicationException(ApiErrorCode code) {
        this(code, code.getPrimaryMessage(), code.getSecondaryMessage());
    }

    public ApplicationException(
            ApiErrorCode code,
            String primaryMessage,
            String secondaryMessage
    ) {
        super(secondaryMessage);
        this.code = code;
        this.primaryMessage = primaryMessage;
        this.secondaryMessage = secondaryMessage;
    }

    public ApiErrorCode getCode() {
        return code;
    }

    public String getPrimaryMessage() {
        return primaryMessage;
    }

    public String getSecondaryMessage() {
        return secondaryMessage;
    }
}