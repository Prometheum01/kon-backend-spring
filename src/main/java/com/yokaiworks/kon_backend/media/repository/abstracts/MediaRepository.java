package com.yokaiworks.kon_backend.media.repository.abstracts;

import com.yokaiworks.kon_backend.media.model.dto.MediaFilterDto;
import com.yokaiworks.kon_backend.media.model.entity.Media;

import java.util.List;
import java.util.Optional;

/**
 * Media verisi için repository contract.
 * Service bu interface'e bağlıdır — implementasyona değil.
 * İleride cache, farklı DB vs. eklenirse service değişmez.
 */
public interface MediaRepository {

    /** Filtreli ve sayfalı liste. */
    List<Media> findAll(MediaFilterDto filter);

    /** Toplam kayıt sayısı (pagination için). */
    int countAll(MediaFilterDto filter);

    /** ID ile tek media. */
    Optional<Media> findById(int id);

    /** Media'nın genre listesi. */
    List<String> findGenresByMediaId(int mediaId);

    /** Tüm genre isimlerinin listesi. */
    List<String> findAllGenres();

    /** Media'nın tag listesi. */
    List<MediaTagData> findTagsByMediaId(int mediaId);

    /** Media'nın stüdyo listesi. */
    List<MediaStudioData> findStudiosByMediaId(int mediaId);

    /** Media'nın dış linkleri. */
    List<MediaExternalLinkData> findExternalLinksByMediaId(int mediaId);

    /** Media'nın sıralamaları. */
    List<MediaRankingData> findRankingsByMediaId(int mediaId);

    /** Media'nın ilişkili media listesi. */
    List<MediaRelationData> findRelationsByMediaId(int mediaId);

    /** Media'nın bir sonraki yayın bölümü. */
    Optional<AiringData> findNextAiringByMediaId(int mediaId);

    // -------------------------------------------------------------------------
    // İç veri sınıfları — DB satırlarını taşır, DTO değil
    // -------------------------------------------------------------------------

    record MediaTagData(
            int     id,
            String  name,
            String  category,
            int     rank,
            boolean isGeneralSpoiler,
            boolean isMediaSpoiler
    ) {}

    record MediaStudioData(
            int     id,
            String  name,
            boolean isMain,
            boolean isAnimationStudio
    ) {}

    record MediaExternalLinkData(
            String site,
            String url,
            String type,
            String language,
            String icon,
            String color
    ) {}

    record MediaRankingData(
            int     rank,
            String  type,
            String  context,
            boolean allTime,
            Integer year,
            String  season
    ) {}

    record MediaRelationData(
            int    relatedId,
            String relationType
    ) {}

    record AiringData(
            int  episode,
            long airingAt
    ) {}
}