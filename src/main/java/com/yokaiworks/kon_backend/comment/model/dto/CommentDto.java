package com.yokaiworks.kon_backend.comment.model.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Yorum response DTO'su.
 * replies sadece ana yorumlarda dolu gelir (bir seviye).
 */
public record CommentDto(
        Long           id,
        int            mediaId,
        AuthorDto      author,
        Long           parentId,
        String         body,        // isDeleted ise "[silindi]" gelir
        boolean        isSpoiler,
        boolean        isEdited,
        boolean        isDeleted,
        int            likeCount,
        int            dislikeCount,
        Boolean        userLike,    // null = giriş yapılmamış, true = beğendi, false = beğenmedi
        List<CommentDto> replies,   // null = reply, dolu = ana yorum
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public record AuthorDto(
            Long   id,
            String username,
            String avatarUrl
    ) {}
}