package com.paisa.common;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Turns every error into {"message": "..."} so the screens can show it. */
@RestControllerAdvice
public class ErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(ErrorHandler.class);

    public record ErrorBody(String message, Map<String, String> fields) {
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorBody> known(ApiException e) {
        return body(e.getStatus(), e.getMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorBody> invalid(MethodArgumentNotValidException e) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError f : e.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(f.getField(), f.getDefaultMessage());
        }
        String first = fields.isEmpty() ? "Check the form and try again." : fields.values().iterator().next();
        return body(400, first, fields);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorBody> unreadable(Exception e) {
        return body(400, "Some of the values are not in the right format.", Map.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorBody> tooBig(MaxUploadSizeExceededException e) {
        return body(413, "The file is larger than 10 MB.", Map.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorBody> noSuchPage(NoResourceFoundException e) {
        return body(404, "This address does not exist.", Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> unexpected(Exception e) {
        if (e instanceof ErrorResponse known && known.getStatusCode().value() < 500) { // a missing field, a wrong method
            return body(known.getStatusCode().value(), "This request is not complete.", Map.of());
        }
        log.error("Unexpected error", e);
        return body(500, "Something went wrong on our side. Try again in a moment.", Map.of());
    }

    private static ResponseEntity<ErrorBody> body(int status, String message, Map<String, String> fields) {
        return ResponseEntity.status(status).body(new ErrorBody(message, fields));
    }
}
