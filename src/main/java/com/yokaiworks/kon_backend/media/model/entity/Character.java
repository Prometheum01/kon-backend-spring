package com.yokaiworks.kon_backend.media.model.entity;

import java.time.OffsetDateTime;
import java.util.List;

public record Character(
        int id,
        String nameFirst,
        String nameMiddle,
        String nameLast,
        String nameFull,
        String nameNative,
        List<String> nameAlternative,
        List<String> nameAlternativeSpoiler,
        String imageLarge,
        String imageMedium,
        String description,
        String gender,
        String bloodType,
        String age,
        Integer birthYear,
        Integer birthMonth,
        Integer birthDay,
        Integer favourites,
        String siteUrl,
        OffsetDateTime syncedAt
) {}