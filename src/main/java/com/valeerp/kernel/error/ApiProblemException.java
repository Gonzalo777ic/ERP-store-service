package com.valeerp.kernel.error;

import org.springframework.http.HttpStatus;

/** Error de aplicación con estado HTTP y código propios. */
public class ApiProblemException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiProblemException(ErrorCode code, String message) {
        this(code.status(), code.name(), message);
    }

    public ApiProblemException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiProblemException notFound(String message) {
        return new ApiProblemException(ErrorCode.NOT_FOUND, message);
    }

    public static ApiProblemException invalid(String message) {
        return new ApiProblemException(ErrorCode.VALIDATION_ERROR, message);
    }

    public static ApiProblemException conflict(String message) {
        return new ApiProblemException(ErrorCode.CONFLICT, message);
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
