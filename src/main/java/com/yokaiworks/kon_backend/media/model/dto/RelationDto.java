package com.yokaiworks.kon_backend.media.model.dto;

/**
 * İlişkili media kartı.
 * "Sequel", "Prequel", "Side Story" gibi ilişkiler için.
 */
public record RelationDto(
        int          id,
        String       relationType,    // SEQUEL | PREQUEL | SIDE_STORY | PARENT ...
        String       type,            // ANIME | MANGA
        String       format,
        String       status,
        TitleDto     title,
        CoverImageDto coverImage
) {

    public record TitleDto(
            String romaji,
            String english,
            String native_
    ) {}

    public record CoverImageDto(
            String large,
            String medium,
            String color
    ) {}
}