package com.yokaiworks.kon_backend.watchparty.model.entity;

import java.time.OffsetDateTime;

/**
 * watch_parties tablosunu temsil eder.
 * roomId Node.js tarafından üretilir, Spring bunu takip eder.
 */
public record WatchParty(
        Long           id,
        String         roomId,
        Long           hostUserId,
        Integer        mediaId,
        boolean        isPublic,
        boolean        hasPassword,
        String         currentUrl,
        String         status,         // ACTIVE | ENDED
        int            participantCount,
        OffsetDateTime createdAt,
        OffsetDateTime endedAt
) {}