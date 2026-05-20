package com.yokaiworks.kon_backend.forum.model.dto;

import java.time.OffsetDateTime;

/**
 * Forum post (yanıt) response DTO'su.
 */
public record PostDto(
        Long           id,
        Long           threadId,
        ThreadDtos.AuthorDto author,
        QuoteDto       quote,          // null ise alıntı yok
        String         body,
        boolean        isSpoiler,
        boolean        isEdited,
        boolean        isDeleted,
        int            likeCount,
        Boolean        isLiked,        // null = giriş yapılmamış
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    /** Alıntı yapılan post özeti */
    public record QuoteDto(
            Long   postId,
            String authorUsername,
            String bodyPreview      // İlk 200 karakter
    ) {}
}