package com.yokaiworks.kon_backend.list.model.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Custom liste response'u.
 */
public record CustomListDto(
        Long            id,
        String          ownerUsername,
        String          name,
        String          slug,
        String          description,
        boolean         isPublic,
        String          coverImageUrl,
        int             entryCount,
        List<ReactionSummaryDto> reactions,
        OffsetDateTime  createdAt,
        OffsetDateTime  updatedAt
) {
    /** Bir emoji tipi için toplam sayı ve giriş yapan kullanıcı reaksiyon verdiyse */
    public record ReactionSummaryDto(
            String  emoji,
            int     count,
            boolean isReacted   // giriş yapan kullanıcı bu emoji'yi verdiyse true
    ) {}
}