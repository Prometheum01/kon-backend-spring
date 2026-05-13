package com.yokaiworks.kon_backend.list.model.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Kullanıcının standart izleme/okuma listesindeki bir kayıt.
 * Bir kullanıcı bir media için sadece bir kayıt tutabilir.
 */
public record UserMediaEntry(
        Long        id,
        Long        userId,
        int         mediaId,
        String      status,         // media_list_status enum
        BigDecimal  score,          // 0-10
        int         progress,       // İzlenen bölüm / okunan bölüm
        int         progressVolumes,
        int         repeatCount,
        String      notes,
        boolean     isPrivate,
        LocalDate   startedAt,
        LocalDate   finishedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}