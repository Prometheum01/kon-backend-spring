package com.yokaiworks.kon_backend.list.model.dto;

/**
 * Custom liste içerisindeki medya elemanı DTO.
 */
public record CustomListEntryDto(
        int    mediaId,
        String note,
        String titleRomaji,
        String titleEnglish,
        String coverImageMedium,
        String coverColor,
        String type,
        String format,
        String status
) {}
