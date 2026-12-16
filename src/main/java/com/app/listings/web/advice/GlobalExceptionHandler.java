package com.app.listings.web.advice;

import com.app.listings.domain.exception.EmailAlreadyExistsException;
import com.app.listings.domain.exception.ResourceNotFoundException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.accept.InvalidApiVersionException;
import com.app.listings.messaging.exception.InvalidMessageException;
import com.app.listings.messaging.exception.BrokerUnavailableException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global exception handler. Every error is an RFC 9457 {@link ProblemDetail}
 * ({@code application/problem+json}: type, title, status, detail, instance),
 * see exercise.md, Conventions.
 *
 * PROVIDED:
 * <ul>
 * <li>inherited from {@link ResponseEntityExceptionHandler}: the Spring MVC
 * exceptions (400 unreadable body, type mismatch, missing or invalid
 * parameter, unknown API version; 404 unknown path; 405; 406; 415);</li>
 * <li>422: bean validation of a request body, with a {@code fields} map;</li>
 * <li>409: {@link EmailAlreadyExistsException};</li>
 * <li>500: catch-all for any other exception.</li>
 * </ul>
 *
 * To be extended with the exceptions of your own code (exercise.md,
 * Appendix C): a domain exception needs its own handler here, otherwise it
 * reaches the catch-all and returns 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // ------------- Validation Handlers -------------------

    /**
     * Returns HTTP 422 with validation errors grouped by field.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Invalid request content");

        Map<String, String> fields = new LinkedHashMap<>();

        ex.getBindingResult().getFieldErrors().forEach(fe -> fields.put(fe.getField(), fe.getDefaultMessage()));

        problem.setProperty("fields", fields);

        return handleExceptionInternal(
                ex, problem, headers,
                HttpStatus.UNPROCESSABLE_ENTITY, request);
    }

    /**
     * Maps conversation business rule violations to HTTP 422
     * using the existing field-level validation error contract.
     */
    @ExceptionHandler(InvalidMessageException.class)
    public ProblemDetail handleInvalidMessage(InvalidMessageException ex) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY,
                ex.getMessage());

        problem.setProperty("fields", ex.getFields());

        return problem;
    }

    // ------------- Specific Exception Handlers -------------------

    /**
     * Maps duplicate email registrations to HTTP 409.
     */
    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ProblemDetail handleEmailTaken(EmailAlreadyExistsException ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                ex.getMessage());
    }

    /**
     * Maps missing or inaccessible resources to HTTP 404.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(ResourceNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                ex.getMessage());
    }

    /**
     * Maps resource-level authorization failures to HTTP 403.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                ex.getMessage());
    }

    /**
     * Maps invalid API versions to HTTP 400 with the available versions.
     */
    @ExceptionHandler(InvalidApiVersionException.class)
    public ProblemDetail handleInvalidApiVersion(InvalidApiVersionException ex) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                ex.getMessage());

        problem.setProperty("availableVersions", new String[] { "V1", "V2" });

        return problem;
    }

    /**
     * Maps broker unavailability to HTTP 503.
     */
    @ExceptionHandler(BrokerUnavailableException.class)
    public ProblemDetail handleBrokerUnavailable(
            BrokerUnavailableException ex) {

        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                ex.getMessage());
    }

    // ------------- Fallback Exception Handler -------------------

    /**
     * Handles unexpected exceptions as HTTP 500.
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneric(Exception ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                ex.getMessage());
    }
}
