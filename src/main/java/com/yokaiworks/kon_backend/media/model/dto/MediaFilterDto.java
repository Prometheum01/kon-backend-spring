package com.yokaiworks.kon_backend.media.model.dto;

/**
 * /api/media endpoint'ine gelen query parametreleri.
 *
 * Örnek:
 * GET /api/media?type=ANIME&genre=Action&format=TV&sort=SCORE&page=1&perPage=20
 * GET /api/media?type=ANIME   →  anime listesi
 * GET /api/media?type=MANGA   →  manga listesi
 */
public record MediaFilterDto(
        String  type,        // ANIME | MANGA | null (ikisi de)
        String  format,      // TV | MOVIE | OVA | ONA | MANGA | NOVEL ...
        String  status,      // FINISHED | RELEASING | NOT_YET_RELEASED
        String  season,      // WINTER | SPRING | SUMMER | FALL
        Integer seasonYear,
        String  genre,       // Action | Romance | Comedy ...
        String  search,      // başlık arama (romaji, english, native)
        String  sort,        // SCORE | POPULARITY | TRENDING | TITLE | START_DATE
        int     page,
        int     perPage
) {
    public MediaFilterDto {
        if (page <= 0)    page    = 1;
        if (perPage <= 0) perPage = 20;
        if (perPage > 50) perPage = 50;    // max 50, DoS önlemi
        if (sort == null) sort    = "POPULARITY";
    }

    public int offset() {
        return (page - 1) * perPage;
    }
}