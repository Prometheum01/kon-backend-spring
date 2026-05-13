package com.yokaiworks.kon_backend.config;

import com.yokaiworks.kon_backend.auth.model.dto.AuthDtos.MessageResponse;
import com.yokaiworks.kon_backend.auth.service.AuthService.AuthException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tüm controller'lardaki exception'ları yakalar ve
 * düzgün HTTP response'larına dönüştürür.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Validation hataları (@Valid başarısız olunca)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        f -> f.getDefaultMessage() != null ? f.getDefaultMessage() : "Geçersiz değer"
                ));
        return ResponseEntity.badRequest().body(errors);
    }

    // Auth hataları (yanlış şifre, duplicate username vs.)
    @ExceptionHandler(AuthException.class)
    public ResponseEntity<MessageResponse> handleAuth(AuthException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new MessageResponse(ex.getMessage()));
    }

    // Beklenmeyen hatalar
    @ExceptionHandler(Exception.class)
    public ResponseEntity<MessageResponse> handleGeneral(Exception ex) {
        log.error("Unhandled exception: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new MessageResponse("Bir hata oluştu"));
    }
}