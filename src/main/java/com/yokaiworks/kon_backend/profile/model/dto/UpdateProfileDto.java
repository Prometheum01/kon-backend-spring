package com.yokaiworks.kon_backend.profile.model.dto;

import jakarta.validation.constraints.Size;

/**
 * Profil güncelleme isteği.
 * Tüm alanlar opsiyonel — sadece gönderilen alanlar güncellenir.
 */
public record UpdateProfileDto(
        @Size(max = 300, message = "Bio en fazla 300 karakter olabilir")
        String bio,

        @Size(max = 30, message = "Pronouns en fazla 30 karakter olabilir")
        String pronouns,

        @Size(max = 100, message = "Konum en fazla 100 karakter olabilir")
        String location,

        @Size(max = 200, message = "Website URL en fazla 200 karakter olabilir")
        String websiteUrl,

        String avatarUrl,
        String bannerUrl
) {}