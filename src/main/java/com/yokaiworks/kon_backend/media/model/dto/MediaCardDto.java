package com.yokaiworks.kon_backend.media.model.dto;

import java.util.List;

/**
 * Anime/manga listesinde her kartın gösterdiği minimal bilgi.
 * Detay sayfasına girmeden önce kullanıcının göreceği şey.
 */
public record MediaCardDto(
        int              id,
        String           type,
        String           format,
        String           status,
        TitleDto         title,
        CoverImageDto    coverImage,
        Integer          episodes,     // null → manga
        Integer          chapters,     // null → anime
        String           season,
        Integer          seasonYear,
        ScoreDto         score,
        Integer          popularity,
        List<String>     genres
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

    public record ScoreDto(
            Integer anilist,   // 0-100
            Double  mal,       // 0-10, nullable
            Double  kon,       // 0-10, nullable
            Integer voteCount  // toplam oy sayısı
    ) {}
}