package com.icmtools.security.shared.domain.enums;

import org.springframework.http.HttpStatus;

public enum ApiErrorCode {

    FILE_IMPORT_ERROR(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Error en la importación",
            "No fue posible completar la importación del archivo.",
            "Intenta nuevamente más tarde o contacta al área de soporte.",
            MessageType.ERROR
    ),

    ACCESS_DENIED(
            HttpStatus.FORBIDDEN,
            "Aviso: Acceso Denegado",
            "El portal de ICMTools solo es accesible desde ICM Web.",
            "Acceso bloqueado por seguridad.",
            MessageType.ERROR
    ),

    ICM_TOKEN_INVALID(
            HttpStatus.FORBIDDEN,
            "Error: Acceso Denegado",
            "El portal de ICMTools solo es accesible desde ICM Web.",
            "Token de acceso inválido.",
            MessageType.ERROR
    ),

    ICM_TOKEN_EXPIRED(
            HttpStatus.FORBIDDEN,
            "Error: Acceso Denegado",
            "El portal de ICMTools solo es accesible desde ICM Web.",
            "Token de acceso caducado.",
            MessageType.ERROR
    ),

    USER_NOT_AUTHORIZED(
            HttpStatus.FORBIDDEN,
            "Acceso Denegado",
            "No tienes autorización para acceder a este recurso.",
            "Contacta al administrador si consideras que esto es un error.",
            MessageType.WARNING
    ),

    SYSTEM_MAINTENANCE(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Aviso: Mantenimiento",
            "El sistema no se encuentra disponible debido a un mantenimiento, para cualquier duda favor de contactar al área de soporte ICM.",
            "Temporalmente fuera de servicio.",
            MessageType.WARNING
    ),

    AUTHENTICATION_ERROR(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Error en autenticación",
            "No fue posible completar la autenticación.",
            "Ocurrió un error inesperado.",
            MessageType.ERROR
    ),

    VALIDATION_SERVICE_ERROR(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Error en la autentificación",
            "No se pudo conectar con el servicio de validación.",
            "Ocurrió un error al consultar el servicio.",
            MessageType.ERROR
    ),

    INTERNAL_ERROR(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Error interno",
            "Ocurrió un error inesperado.",
            "Intenta nuevamente más tarde.",
            MessageType.ERROR
    );

    private final HttpStatus status;
    private final String title;
    private final String primaryMessage;
    private final String secondaryMessage;
    private final MessageType type;

    ApiErrorCode(
            HttpStatus status,
            String title,
            String primaryMessage,
            String secondaryMessage,
            MessageType type
    ) {
        this.status = status;
        this.title = title;
        this.primaryMessage = primaryMessage;
        this.secondaryMessage = secondaryMessage;
        this.type = type;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }

    public String getPrimaryMessage() {
        return primaryMessage;
    }

    public String getSecondaryMessage() {
        return secondaryMessage;
    }

    public MessageType getType() {
        return type;
    }
}