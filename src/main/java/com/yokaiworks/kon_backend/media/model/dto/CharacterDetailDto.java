package com.yokaiworks.kon_backend.media.model.dto;

import java.util.List;

/**
 * Karakter detay sayfası.
 */
public record CharacterDetailDto(
        int              id,
        String           nameFull,
        String           nameNative,
        List<String>     nameAlternative,
        String           imageLarge,
        String           description,
        String           gender,
        String           age,
        String           bloodType,
        FuzzyDateDto     dateOfBirth,
        int              favourites,
        List<AppearanceDto> appearances
) {

    public record FuzzyDateDto(
            Integer year,
            Integer month,
            Integer day
    ) {}

    public record AppearanceDto(
            int    mediaId,
            String role,
            String titleRomaji,
            String titleEnglish,
            String coverImageMedium
    ) {}
}