package com.yokaiworks.kon_backend.list.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Custom liste oluşturma/güncelleme isteği.
 */
public record CreateCustomListDto(
        @NotBlank(message = "Liste adı boş olamaz")
        @Size(max = 100, message = "Liste adı en fazla 100 karakter olabilir")
        String name,

        @Size(max = 500, message = "Açıklama en fazla 500 karakter olabilir")
        String description,

        boolean isPublic,

        String coverImageUrl
) {}