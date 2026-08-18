package com.yokaiworks.kon_backend.media.model.dto;

import java.util.List;

/**
 * Tek bir anime/manga'nın detay sayfasında gösterilen tam bilgi.
 *
 * userContext şimdilik null — ileride giriş yapan kullanıcının
 * bu media ile ilişkisi buraya gelecek:
 * { listStatus: "WATCHING", episode: 5, rating: 9 }
 */
public record MediaDetailDto(
        int              id,
        Integer          idMal,
        String           type,
        String           format,
        String           status,
        String           source,
        String           countryOfOrigin,
        boolean          isAdult,
        TitleDto         title,
        List<String>     synonyms,
        String           description,
        CoverImageDto    coverImage,
        String           bannerImage,
        TrailerDto       trailer,
        Integer          episodes,
        Integer          duration,
        Integer          chapters,
        Integer          volumes,
        String           season,
        Integer          seasonYear,
        FuzzyDateDto     startDate,
        FuzzyDateDto     endDate,
        ScoreDto         score,
        Integer          popularity,
        Integer          favourites,
        Integer          trending,
        List<String>     genres,
        List<TagDto>     tags,
        List<StudioDto>  studios,
        List<ExternalLinkDto> externalLinks,
        List<RankingDto> rankings,
        AiringDto        nextAiringEpisode,
        String           siteUrl,

        // Şimdilik null, ileride kullanıcı bağlamı gelecek
        Object           userContext
) {

    public record TitleDto(
            String romaji,
            String english,
            String native_
    ) {}

    public record CoverImageDto(
            String extraLarge,
            String large,
            String medium,
            String color
    ) {}

    public record ScoreDto(
            Integer anilist,
            Double  mal,
            Double  kon,
            Integer voteCount
    ) {}

    public record TrailerDto(
            String id,
            String site,
            String thumbnail
    ) {}

    public record FuzzyDateDto(
            Integer year,
            Integer month,
            Integer day
    ) {}

    public record TagDto(
            int     id,
            String  name,
            String  category,
            int     rank,
            boolean isGeneralSpoiler,
            boolean isMediaSpoiler
    ) {}

    public record StudioDto(
            int     id,
            String  name,
            boolean isMain,
            boolean isAnimationStudio
    ) {}

    public record ExternalLinkDto(
            String site,
            String url,
            String type,
            String language,
            String icon,
            String color
    ) {}

    public record RankingDto(
            int     rank,
            String  type,
            String  context,
            boolean allTime,
            Integer year,
            String  season
    ) {}

    public record AiringDto(
            int  episode,
            long airingAt
    ) {}
}