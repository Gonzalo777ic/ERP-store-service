package com.valeerp.kernel.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/** Códigos de error estables con su título y mensaje por defecto. */
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Solicitud inválida", "La solicitud contiene datos inválidos."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "No autenticado", "Debes iniciar sesión para continuar."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Acceso denegado", "No tienes permiso para realizar esta acción."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "No encontrado", "El recurso solicitado no existe."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Método no permitido", "El método HTTP no está permitido."),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "Formato no aceptable", "No se puede responder en el formato solicitado."),
    CONFLICT(HttpStatus.CONFLICT, "Conflicto", "La operación entra en conflicto con el estado actual del recurso."),
    IDEMPOTENCY_CONFLICT(HttpStatus.CONFLICT, "Conflicto de idempotencia", "La clave de idempotencia ya se usó con otra solicitud."),
    IDEMPOTENCY_IN_PROGRESS(HttpStatus.CONFLICT, "Solicitud en curso", "Ya se está procesando una solicitud con esta clave de idempotencia."),
    GONE(HttpStatus.GONE, "Recurso retirado", "El recurso solicitado ya no está disponible."),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "Contenido demasiado grande", "El contenido enviado es demasiado grande."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de contenido no admitido", "El tipo de contenido no está admitido."),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Demasiadas solicitudes", "Demasiadas solicitudes. Inténtalo de nuevo más tarde."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno", "Ocurrió un error inesperado. Inténtalo de nuevo más tarde.");

    private final HttpStatus status;
    private final String title;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String title, String defaultMessage) {
        this.status = status;
        this.title = title;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String title() {
        return title;
    }

    public String defaultMessage() {
        return defaultMessage;
    }

    public static ErrorCode forStatus(HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return INTERNAL_ERROR;
        }
        for (ErrorCode code : values()) {
            if (code.status.value() == status.value()) {
                return code;
            }
        }
        return VALIDATION_ERROR;
    }
}
