package com.unmute.controller;

import com.unmute.dto.AuthDtos.ErrorResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns common API errors into {@code {"message": "..."}} with a fitting status. */
@RestControllerAdvice
public class ApiExceptionHandler {

    /** Creates the handler; Spring finds it through {@code @RestControllerAdvice}. */
    public ApiExceptionHandler() {
    }

    /**
     * A request body that failed validation: answers with the first problem found.
     *
     * @param e the validation failure
     * @return 400 with the first field's message
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> invalid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse("Invalid request");
        return ResponseEntity.badRequest().body(new ErrorResponse(message));
    }

    /**
     * An error a controller or service raised on purpose.
     *
     * @param e the error
     * @return its status and message
     */
    @ExceptionHandler(ApiException.class)
    ResponseEntity<ErrorResponse> api(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(new ErrorResponse(e.getMessage()));
    }

    /**
     * A request body that is missing or isn't valid JSON.
     *
     * @return 400 with a short explanation
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> unreadable() {
        return ResponseEntity.badRequest().body(new ErrorResponse("Request body is missing or malformed"));
    }

    /**
     * Two sign-ups racing for the same username or email: the database's unique constraint
     * catches the second one.
     *
     * @return 409 saying the username or email is taken
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorResponse> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("Username or email already in use"));
    }
}
