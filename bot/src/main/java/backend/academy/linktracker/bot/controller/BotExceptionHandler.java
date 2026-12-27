package backend.academy.linktracker.bot.controller;

import backend.academy.linktracker.bot.dto.ApiErrorResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;

@RestControllerAdvice
public class BotExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleBadRequest(IllegalArgumentException exception) {
        return buildError(HttpStatus.BAD_REQUEST, "Некорректный запрос", exception, new String[0]);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        List<String> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .toList();
        return buildError(HttpStatus.BAD_REQUEST, "Некорректный запрос", exception, errors.toArray(new String[0]));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleNotReadable(HttpMessageNotReadableException exception) {
        String message = exception.getMostSpecificCause() != null
                ? exception.getMostSpecificCause().getMessage()
                : exception.getMessage();
        return buildError(HttpStatus.BAD_REQUEST, "Некорректный запрос", exception, new String[] {message});
    }

    @ExceptionHandler(HttpClientErrorException.Conflict.class)
    public ResponseEntity<ApiErrorResponse> handleConflict(HttpClientErrorException.Conflict exception) {
        return buildError(HttpStatus.CONFLICT, "Конфликт", exception, new String[0]);
    }

    private ResponseEntity<ApiErrorResponse> buildError(
            HttpStatus status, String description, Exception exception, String[] stacktrace) {
        ApiErrorResponse response = new ApiErrorResponse(
                description,
                String.valueOf(status.value()),
                exception.getClass().getSimpleName(),
                exception.getMessage(),
                stacktrace);
        return ResponseEntity.status(status).body(response);
    }

    private String formatFieldError(FieldError fieldError) {
        String message = fieldError.getDefaultMessage();
        if (message == null) {
            message = "";
        }
        return "%s: %s".formatted(fieldError.getField(), message);
    }
}
