package com.yokaiworks.kon_backend.forum.model.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Thread response DTO'ları.
 * ThreadCardDto → listede minimal bilgi
 * ThreadDetailDto → detay sayfası
 */
public final class ThreadDtos {

    private ThreadDtos() {}

    /** Thread listesinde gösterilen kart */
    public record ThreadCardDto(
            Long           id,
            String         categorySlug,
            AuthorDto      author,
            FlairDto       flair,
            String         title,
            boolean        isPinned,
            boolean        isSpoiler,
            String         status,
            int            postCount,
            int            likeCount,
            int            viewCount,
            List<MediaTagDto> tags,      // İlişkili animeler
            Boolean        isLiked,      // null = giriş yapılmamış
            OffsetDateTime lastPostAt,
            OffsetDateTime createdAt
    ) {}

    /** Thread detay sayfası */
    public record ThreadDetailDto(
            Long           id,
            CategoryDto    category,
            AuthorDto      author,
            FlairDto       flair,
            String         title,
            String         body,
            boolean        isPinned,
            boolean        isSpoiler,
            String         status,
            int            postCount,
            int            likeCount,
            int            viewCount,
            List<MediaTagDto> tags,
            Boolean        isLiked,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {}

    // --- Alt DTO'lar ---

    public record AuthorDto(
            Long   id,
            String username,
            String avatarUrl,
            String role
    ) {}

    public record FlairDto(
            int    id,
            String name,
            String color
    ) {}

    public record MediaTagDto(
            int     mediaId,
            String  titleRomaji,
            String  titleEnglish,
            String  coverImageMedium,
            Integer episode           // null ise genel, dolu ise bölüm özelinde
    ) {}

    public record CategoryDto(
            int    id,
            String name,
            String slug
    ) {}
}