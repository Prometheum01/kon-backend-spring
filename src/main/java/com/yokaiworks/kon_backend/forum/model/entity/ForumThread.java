package com.yokaiworks.kon_backend.forum.model.entity;

import java.time.OffsetDateTime;

/**
 * forum_threads tablosunu temsil eder.
 */
public record ForumThread(
        Long           id,
        int            categoryId,
        Long           userId,
        Integer        flairId,
        String         title,
        String         body,
        String         status,      // OPEN | LOCKED | DELETED
        boolean        isPinned,
        boolean        isSpoiler,
        int            viewCount,
        int            postCount,
        int            likeCount,
        OffsetDateTime lastPostAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}