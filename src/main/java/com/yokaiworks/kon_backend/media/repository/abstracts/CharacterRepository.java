package com.yokaiworks.kon_backend.media.repository.abstracts;

import com.yokaiworks.kon_backend.media.model.entity.Character;

import java.util.List;
import java.util.Optional;

public interface CharacterRepository {

    /** Media'nın karakter listesi (sayfalı, role sıralı: MAIN önce). */
    List<CharacterWithRole> findByMediaId(int mediaId, int limit, int offset);

    /** Toplam karakter sayısı (bir media için). */
    int countByMediaId(int mediaId);

    /** ID ile karakter detayı. */
    Optional<Character> findById(int id);

    /** Karakterin seslendirmenleri (anime + dil bazlı). */
    List<VoiceActorData> findVoiceActorsByCharacterAndMedia(int characterId, int mediaId);

    /** Karakterin geçtiği animeler. */
    List<CharacterAppearance> findAppearancesByCharacterId(int characterId);

    // -------------------------------------------------------------------------
    // İç veri sınıfları
    // -------------------------------------------------------------------------

    record CharacterWithRole(
            Character character,
            String    role       // MAIN | SUPPORTING | BACKGROUND
    ) {}

    record VoiceActorData(
            int    staffId,
            String nameFull,
            String language,
            String imageLarge
    ) {}

    record CharacterAppearance(
            int    mediaId,
            String role,
            String titleRomaji,
            String titleEnglish,
            String coverImageMedium
    ) {}
}