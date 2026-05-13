package com.yokaiworks.kon_backend.list.model.entity;

import java.time.OffsetDateTime;

/**
 * Kullanıcının oluşturduğu özel liste.
 */
public record CustomList(
        Long        id,
        Long        userId,
        String      name,
        String      description,
        boolean     isPublic,
        String      coverImageUrl,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}