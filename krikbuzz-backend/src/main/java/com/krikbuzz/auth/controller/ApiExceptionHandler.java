package com.krikbuzz.auth.controller;

import com.krikbuzz.common.exception.DuplicateResourceException;
import com.krikbuzz.common.exception.InvalidDeliveryException;
import com.krikbuzz.common.exception.InvalidMatchStateException;
import com.krikbuzz.common.exception.InvalidPlayerSelectionException;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleResponseStatus(
            ResponseStatusException exception, HttpServletRequest request) {
        HttpStatusCode status = exception.getStatusCode();
        String message = exception.getReason() == null ? "Request failed" : exception.getReason();
        return ResponseEntity.status(status).body(error(status, message, request));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("Invalid request");
        return ResponseEntity.badRequest().body(error(HttpStatus.BAD_REQUEST, message, request));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(
            ResourceNotFoundException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(error(HttpStatus.NOT_FOUND, exception.getMessage(), request));
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(
            DuplicateResourceException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(error(HttpStatus.CONFLICT, exception.getMessage(), request));
    }

    @ExceptionHandler(InvalidMatchStateException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidRequest(
            InvalidMatchStateException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(error(HttpStatus.CONFLICT, exception.getMessage(), request));
    }

    @ExceptionHandler({InvalidDeliveryException.class, InvalidPlayerSelectionException.class})
    public ResponseEntity<ApiErrorResponse> handleInvalidDelivery(
            RuntimeException exception, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(error(HttpStatus.BAD_REQUEST, exception.getMessage(), request));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
            DataIntegrityViolationException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error(HttpStatus.CONFLICT,
                "The request conflicts with an existing database relationship or unique value", request));
    }

    private ApiErrorResponse error(HttpStatusCode status, String message, HttpServletRequest request) {
        String label = status instanceof HttpStatus httpStatus ? httpStatus.getReasonPhrase() : "Request Failed";
        return new ApiErrorResponse(LocalDateTime.now(), status.value(), label, message, request.getRequestURI());
    }

    public record ApiErrorResponse(LocalDateTime timestamp, int status, String error, String message, String path) {
    }

    public record ErrorResponse(String error) {
    }
}
