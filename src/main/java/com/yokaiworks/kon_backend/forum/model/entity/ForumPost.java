package com.yokaiworks.kon_backend.forum.model.entity;

import java.time.OffsetDateTime;

/**
 * forum_posts tablosunu temsil eder.
 * Flat yapı — nested yok, quote ile referans.
 */
public record ForumPost(
        Long           id,
        Long           threadId,
        Long           userId,
        Long           quotePostId,
        String         body,
        boolean        isSpoiler,
        boolean        isEdited,
        boolean        isDeleted,
        int            likeCount,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}