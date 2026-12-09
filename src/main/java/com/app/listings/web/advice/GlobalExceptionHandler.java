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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global exception handler. Every error is an RFC 9457 {@link ProblemDetail}
 * ({@code application/problem+json}: type, title, status, detail, instance),
 * see exercise.md, Conventions.
 *
 * PROVIDED:
 * <ul>
 *   <li>inherited from {@link ResponseEntityExceptionHandler}: the Spring MVC
 *       exceptions (400 unreadable body, type mismatch, missing or invalid
 *       parameter, unknown API version; 404 unknown path; 405; 406; 415);</li>
 *   <li>422: bean validation of a request body, with a {@code fields} map;</li>
 *   <li>409: {@link EmailAlreadyExistsException};</li>
 *   <li>500: catch-all for any other exception.</li>
 * </ul>
 *
 * To be extended with the exceptions of your own code (exercise.md,
 * Appendix C): a domain exception needs its own handler here, otherwise it
 * reaches the catch-all and returns 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /** 422 instead of Spring's default 400, plus one entry per invalid field. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY, "Invalid request content");
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                fields.put(fe.getField(), fe.getDefaultMessage()));
        problem.setProperty("fields", fields);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.UNPROCESSABLE_ENTITY, request);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ProblemDetail handleEmailTaken(EmailAlreadyExistsException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneric(Exception ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(ResourceNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }
}
