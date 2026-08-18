package com.yokaiworks.kon_backend.auth.model.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Username boş olamaz")
            @Size(min = 3, max = 30, message = "Username 3-30 karakter olmalı")
            @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username sadece harf, rakam ve _ içerebilir")
            String username,

            @NotBlank(message = "E-posta boş olamaz")
            @Email(message = "Geçerli bir e-posta adresi girin")
            String email,

            @NotBlank(message = "Şifre boş olamaz")
            @Size(min = 8, max = 72, message = "Şifre 8-72 karakter olmalı")
            String password
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Kullanıcı adı veya e-posta boş olamaz")
            @JsonAlias({"usernameOrEmail", "username", "email"})
            String identifier,   // username veya email

            @NotBlank(message = "Şifre boş olamaz")
            String password
    ) {}

    public record RefreshRequest(
            @NotBlank(message = "Refresh token boş olamaz")
            String refreshToken
    ) {}

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            UserResponse user
    ) {}

    public record UserResponse(
            Long id,
            String username,
            String email,
            String role,
            boolean isEmailVerified
    ) {}

    public record MessageResponse(
            String message
    ) {}
}