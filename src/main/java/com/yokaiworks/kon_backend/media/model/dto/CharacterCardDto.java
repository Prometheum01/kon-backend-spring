package com.yokaiworks.kon_backend.media.model.dto;

import java.util.List;

/**
 * Media'nın karakter listesinde gösterilen minimal bilgi.
 * Sayfalı gelir — büyük franchise'larda 100+ karakter olabilir.
 */
public record CharacterCardDto(
        int                  id,
        String               nameFull,
        String               nameNative,
        String               imageLarge,
        String               role,           // MAIN | SUPPORTING | BACKGROUND
        List<VoiceActorDto>  voiceActors
) {
    public record VoiceActorDto(
            int    id,
            String nameFull,
            String language,
            String imageLarge
    ) {}
}