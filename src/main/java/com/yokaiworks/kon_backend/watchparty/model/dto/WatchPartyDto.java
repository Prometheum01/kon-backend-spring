package com.yokaiworks.kon_backend.watchparty.model.dto;

import java.time.OffsetDateTime;

/**
 * Frontend'e dönen aktif party bilgisi.
 * "Katıl" butonu extensionId ile extension'ı tetikler.
 */
public record WatchPartyDto(
        String         roomId,
        HostDto        host,
        MediaDto       media,          // null olabilir
        boolean        isPublic,
        boolean        hasPassword,
        int            participantCount,
        OffsetDateTime createdAt
) {
    public record HostDto(
            Long   id,
            String username,
            String avatarUrl
    ) {}

    public record MediaDto(
            int    id,
            String titleRomaji,
            String titleEnglish,
            String coverImageMedium,
            String coverColor
    ) {}
}