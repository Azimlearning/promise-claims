package com.promise.core.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler
    ProblemDetail notFound(ApiExceptions.NotFound e) {
        return problem(HttpStatus.NOT_FOUND, "NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail conflict(ApiExceptions.Conflict e) {
        return problem(HttpStatus.CONFLICT, "CLAIM_CHANGED", e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail rule(ApiExceptions.RuleViolation e) {
        return problem(HttpStatus.valueOf(422), e.code(), e.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setProperty("code", code);
        p.setProperty("correlationId", CorrelationIdFilter.current());
        return p;
    }
}
