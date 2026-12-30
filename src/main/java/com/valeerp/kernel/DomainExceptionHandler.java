package com.valeerp.kernel;

import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.kernel.error.FieldViolation;
import com.valeerp.kernel.error.Problems;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.ArrayList;
import java.util.List;

@RestControllerAdvice
public class DomainExceptionHandler extends ResponseEntityExceptionHandler {

    public static final String NOT_FOUND_CODE = "NOT_FOUND";
    public static final String CONFLICT_CODE = "CONFLICT";

    private static final Logger LOG = LoggerFactory.getLogger(DomainExceptionHandler.class);

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Object> entityNotFound(EntityNotFoundException exception, HttpServletRequest request) {
        return problem(ErrorCode.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler(ApiProblemException.class)
    public ResponseEntity<Object> apiProblem(ApiProblemException exception, HttpServletRequest request) {
        return Problems.response(Problems.withCode(exception.status(), exception.code(), exception.getMessage(),
                request.getRequestURI()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> illegalArgument(IllegalArgumentException exception, HttpServletRequest request) {
        return problem(ErrorCode.VALIDATION_ERROR, exception.getMessage(), request);
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class,
            DataIntegrityViolationException.class})
    public ResponseEntity<Object> persistenceConflict(Exception exception, HttpServletRequest request) {
        LOG.warn("Conflicto de persistencia en {}: {}", request.getRequestURI(), exception.getMessage());
        return problem(ErrorCode.CONFLICT, null, request);
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<Object> domain(DomainException exception, HttpServletRequest request) {
        String code = exception.code();
        if (NOT_FOUND_CODE.equals(code)) {
            return problem(ErrorCode.NOT_FOUND, exception.getMessage(), request);
        }
        if (CONFLICT_CODE.equals(code)) {
            return problem(ErrorCode.CONFLICT, exception.getMessage(), request);
        }
        if (DomainException.DEFAULT_CODE.equals(code)) {
            return problem(ErrorCode.VALIDATION_ERROR, exception.getMessage(), request);
        }
        return Problems.response(Problems.withCode(ErrorCode.VALIDATION_ERROR.status(), code,
                exception.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> accessDenied(AccessDeniedException exception, HttpServletRequest request) {
        return problem(ErrorCode.ACCESS_DENIED, null, request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> unauthenticated(AuthenticationException exception, HttpServletRequest request) {
        return problem(ErrorCode.UNAUTHENTICATED, null, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> constraintViolation(ConstraintViolationException exception,
                                                      HttpServletRequest request) {
        List<FieldViolation> errors = exception.getConstraintViolations().stream()
                .map(violation -> new FieldViolation(String.valueOf(violation.getPropertyPath()), violation.getMessage()))
                .toList();
        return Problems.response(Problems.of(ErrorCode.VALIDATION_ERROR.status(), ErrorCode.VALIDATION_ERROR,
                null, request.getRequestURI(), errors));
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<Object> bind(BindException exception, HttpServletRequest request) {
        return Problems.response(Problems.of(ErrorCode.VALIDATION_ERROR.status(), ErrorCode.VALIDATION_ERROR,
                null, request.getRequestURI(), fieldErrors(exception.getFieldErrors())));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> unexpected(Exception exception, HttpServletRequest request) {
        LOG.error("Error inesperado en {}", request.getRequestURI(), exception);
        return problem(ErrorCode.INTERNAL_ERROR, null, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        if (request instanceof ServletWebRequest servlet && servlet.getResponse() != null
                && servlet.getResponse().isCommitted()) {
            return null;
        }
        ErrorCode code = ErrorCode.forStatus(status);
        String detail = null;
        List<FieldViolation> errors = List.of();
        if (exception instanceof MethodArgumentNotValidException invalid) {
            code = ErrorCode.VALIDATION_ERROR;
            errors = fieldErrors(invalid.getBindingResult().getFieldErrors());
        } else if (exception instanceof HandlerMethodValidationException invalid && status.is4xxClientError()) {
            code = ErrorCode.VALIDATION_ERROR;
            errors = parameterErrors(invalid);
        } else if (exception instanceof ResponseStatusException responseStatus && !status.is5xxServerError()) {
            detail = responseStatus.getReason();
        }
        if (status.is5xxServerError()) {
            LOG.error("Error del servidor", exception);
        }
        String path = request instanceof ServletWebRequest servlet ? servlet.getRequest().getRequestURI() : null;
        HttpHeaders responseHeaders = new HttpHeaders();
        if (headers != null) {
            responseHeaders.putAll(headers);
        }
        responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return new ResponseEntity<>(Problems.of(status, code, detail, path, errors), responseHeaders, status);
    }

    private static ResponseEntity<Object> problem(ErrorCode code, String detail, HttpServletRequest request) {
        return Problems.response(Problems.of(code, detail, request.getRequestURI()));
    }

    private static List<FieldViolation> fieldErrors(List<FieldError> fieldErrors) {
        return fieldErrors.stream()
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList();
    }

    private static List<FieldViolation> parameterErrors(HandlerMethodValidationException exception) {
        List<FieldViolation> errors = new ArrayList<>();
        for (ParameterValidationResult result : exception.getParameterValidationResults()) {
            String name = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(error -> errors.add(new FieldViolation(
                    error instanceof FieldError fieldError ? fieldError.getField() : name,
                    error.getDefaultMessage())));
        }
        return errors;
    }
}
