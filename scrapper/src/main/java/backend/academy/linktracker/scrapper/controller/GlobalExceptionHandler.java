package backend.academy.linktracker.scrapper.controller;

import backend.academy.linktracker.scrapper.dto.ApiErrorResponse;
import backend.academy.linktracker.scrapper.exceptions.ChatAlreadyExistsException;
import backend.academy.linktracker.scrapper.exceptions.ChatNotFoundException;
import backend.academy.linktracker.scrapper.exceptions.InvalidLinkException;
import backend.academy.linktracker.scrapper.exceptions.LinkAlreadyTrackedException;
import backend.academy.linktracker.scrapper.exceptions.LinkNotFoundException;
import backend.academy.linktracker.scrapper.exceptions.RateLimitExceededException;
import backend.academy.linktracker.scrapper.exceptions.TagAlreadyExistsException;
import backend.academy.linktracker.scrapper.exceptions.TagNotFoundException;
import backend.academy.linktracker.scrapper.exceptions.UnsupportedLinkException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ChatAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleChatAlreadyExists(ChatAlreadyExistsException e) {
        return errorResponse(HttpStatus.CONFLICT, "Chat already exists", e);
    }

    @ExceptionHandler(LinkAlreadyTrackedException.class)
    public ResponseEntity<ApiErrorResponse> handleLinkAlreadyTracked(LinkAlreadyTrackedException e) {
        return errorResponse(HttpStatus.CONFLICT, "Link already tracked", e);
    }

    @ExceptionHandler(TagAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleTagAlreadyExists(TagAlreadyExistsException e) {
        return errorResponse(HttpStatus.CONFLICT, "Tag already exists", e);
    }

    @ExceptionHandler({ChatNotFoundException.class, LinkNotFoundException.class, TagNotFoundException.class})
    public ResponseEntity<ApiErrorResponse> handleNotFound(RuntimeException e) {
        return errorResponse(HttpStatus.NOT_FOUND, "Entity not found", e);
    }

    @ExceptionHandler({InvalidLinkException.class, UnsupportedLinkException.class, IllegalArgumentException.class})
    public ResponseEntity<ApiErrorResponse> handleBadRequest(RuntimeException e) {
        return errorResponse(HttpStatus.BAD_REQUEST, "Invalid request", e);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleRateLimitExceeded(RateLimitExceededException e) {
        return errorResponse(HttpStatus.TOO_MANY_REQUESTS, "Rate limit exceeded", e);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .findFirst()
                .orElse("Validation failed");
        return errorResponse(HttpStatus.BAD_REQUEST, "Invalid request", new IllegalArgumentException(message, e));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleNotReadable(HttpMessageNotReadableException e) {
        String message =
                e.getMostSpecificCause() != null ? e.getMostSpecificCause().getMessage() : e.getMessage();
        return errorResponse(HttpStatus.BAD_REQUEST, "Invalid request", new IllegalArgumentException(message, e));
    }

    private ResponseEntity<ApiErrorResponse> errorResponse(HttpStatus status, String description, Exception e) {
        return errorResponse(status, description, e, List.of(), e);
    }

    private ResponseEntity<ApiErrorResponse> errorResponse(
            HttpStatus status, String description, Exception responseException, List<String> details, Throwable cause) {
        log.atWarn()
                .setCause(cause)
                .setMessage("Request failed")
                .addKeyValue("http_status", status.value())
                .addKeyValue("exception", responseException.getClass().getSimpleName())
                .addKeyValue("message", responseException.getMessage())
                .log();
        ApiErrorResponse response = new ApiErrorResponse(
                description,
                String.valueOf(status.value()),
                responseException.getClass().getSimpleName(),
                responseException.getMessage(),
                details);
        return ResponseEntity.status(status).body(response);
    }

    private String formatFieldError(FieldError error) {
        return "%s: %s".formatted(error.getField(), error.getDefaultMessage());
    }
}
