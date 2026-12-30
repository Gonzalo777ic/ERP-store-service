package com.valeerp.kernel.error;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import java.net.URI;
import java.util.List;

/** Construye el ProblemDetail común a todos los errores del servicio. */
public final class Problems {

    private Problems() {
    }

    public static ProblemDetail of(ErrorCode code, String detail, String path) {
        return of(code.status(), code, detail, path, List.of());
    }

    public static ProblemDetail of(HttpStatusCode status, ErrorCode code, String detail, String path,
                                   List<FieldViolation> errors) {
        String message = detail == null || detail.isBlank() ? code.defaultMessage() : detail;
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, message);
        problem.setTitle(code.title());
        if (path != null && !path.isBlank()) {
            try {
                problem.setInstance(URI.create(path));
            } catch (IllegalArgumentException ignored) {
                problem.setInstance(URI.create("/"));
            }
        }
        problem.setProperty("code", code.name());
        problem.setProperty("message", message);
        problem.setProperty("errors", errors == null ? List.of() : List.copyOf(errors));
        return problem;
    }

    public static ProblemDetail withCode(HttpStatusCode status, String code, String detail, String path) {
        ProblemDetail problem = of(status, ErrorCode.forStatus(status), detail, path, List.of());
        if (code != null && code.matches("[A-Z][A-Z0-9_]*")) {
            problem.setProperty("code", code);
        }
        return problem;
    }

    public static ResponseEntity<Object> response(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
