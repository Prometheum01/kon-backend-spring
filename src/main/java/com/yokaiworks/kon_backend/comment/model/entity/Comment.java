package com.yokaiworks.kon_backend.comment.model.entity;

import java.time.OffsetDateTime;

/**
 * media_comments tablosunu temsil eder.
 * parent_id null ise ana yorum, dolu ise reply.
 */
public record Comment(
        Long           id,
        int            mediaId,
        Long           userId,
        Long           parentId,
        String         body,
        boolean        isSpoiler,
        boolean        isEdited,
        boolean        isDeleted,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}