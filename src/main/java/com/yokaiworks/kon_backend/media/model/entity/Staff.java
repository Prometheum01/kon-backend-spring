package com.yokaiworks.kon_backend.media.model.entity;

import java.time.OffsetDateTime;
import java.util.List;

public record Staff(
        int id,
        String nameFirst,
        String nameMiddle,
        String nameLast,
        String nameFull,
        String nameNative,
        List<String> nameAlternative,
        String language,
        String imageLarge,
        String imageMedium,
        String description,
        List<String> primaryOccupations,
        String gender,
        String bloodType,
        Integer age,
        Integer birthYear,
        Integer birthMonth,
        Integer birthDay,
        Integer deathYear,
        Integer deathMonth,
        Integer deathDay,
        String homeTown,
        Integer favourites,
        String siteUrl,
        OffsetDateTime syncedAt
) {}