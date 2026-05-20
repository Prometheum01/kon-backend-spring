package com.yokaiworks.kon_backend.comment.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Yorum oluşturma/güncelleme isteği.
 */
public record CreateCommentDto(
        @NotBlank(message = "Yorum boş olamaz")
        @Size(min = 1, max = 2000, message = "Yorum 1-2000 karakter olmalı")
        String body,

        boolean isSpoiler,

        Long parentId   // null = ana yorum, dolu = reply
) {}