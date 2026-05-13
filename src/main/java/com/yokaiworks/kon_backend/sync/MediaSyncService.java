package com.yokaiworks.kon_backend.sync;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * AniList JSON'unu parse edip veritabanına yazan servis.
 * JdbcTemplate ile direkt SQL kullanıyoruz — code generation yok.
 * Her kayıt için INSERT ... ON CONFLICT DO UPDATE (UPSERT) yapıyoruz.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MediaSyncService {
    private final JdbcTemplate jdbc;

    /**
     * Bir sayfadaki tüm media listesini DB'ye yazar.
     *
     * @param pageNode AniList response'unun "Page" node'u
     * @return Başarıyla yazılan kayıt sayısı
     */
    public int upsertMediaPage(JsonNode pageNode) {
        JsonNode mediaArray = pageNode.path("media");
        if (!mediaArray.isArray() || mediaArray.isEmpty()) return 0;

        int count = 0;
        for (JsonNode media : mediaArray) {
            int mediaId = media.path("id").asInt();
            try {
                upsertMedia(media);
                count++;
            } catch (Exception e) {
                log.error("Failed to upsert media id={}: {}", mediaId, e.getMessage());
            }
        }
        return count;
    }

    @Transactional
    public void upsertMedia(JsonNode m) {
        int mediaId = m.path("id").asInt();

        insertOrUpdateMedia(m, mediaId);
        upsertSynonyms(mediaId, m.path("synonyms"));
        upsertGenres(mediaId, m.path("genres"));
        upsertTags(mediaId, m.path("tags"));
        upsertStudios(mediaId, m.path("studios").path("edges"));
        upsertExternalLinks(mediaId, m.path("externalLinks"));
        upsertRankings(mediaId, m.path("rankings"));
        upsertRelations(mediaId, m.path("relations").path("edges"));
        upsertNextAiringEpisode(mediaId, m.path("nextAiringEpisode"));
        upsertStreamingEpisodes(mediaId, m.path("streamingEpisodes"));
    }

    // -------------------------------------------------------------------------
    // Her tablo için ayrı metot
    // -------------------------------------------------------------------------

    private void insertOrUpdateMedia(JsonNode m, int mediaId) {
        jdbc.update("""
                INSERT INTO media (
                    id, id_mal, type, format, status, source,
                    country_of_origin, is_adult, hashtag, anilist_updated_at,
                    popularity, favourites, trending, average_score, mean_score,
                    episodes, duration, chapters, volumes,
                    season, season_year, season_int, site_url,
                    title_romaji, title_english, title_native, description,
                    start_year, start_month, start_day,
                    end_year, end_month, end_day,
                    cover_image_extra_large, cover_image_large, cover_image_medium, cover_color,
                    banner_image, trailer_id, trailer_site, trailer_thumbnail,
                    synced_at
                ) VALUES (
                    ?, ?, ?::media_type, ?::media_format, ?::media_status, ?::media_source,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?, ?,
                    ?, ?, ?, ?,
                    ?::media_season, ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?,
                    NOW()
                )
                ON CONFLICT (id) DO UPDATE SET
                    status             = EXCLUDED.status,
                    episodes           = EXCLUDED.episodes,
                    chapters           = EXCLUDED.chapters,
                    average_score      = EXCLUDED.average_score,
                    mean_score         = EXCLUDED.mean_score,
                    popularity         = EXCLUDED.popularity,
                    favourites         = EXCLUDED.favourites,
                    trending           = EXCLUDED.trending,
                    anilist_updated_at = EXCLUDED.anilist_updated_at,
                    synced_at          = NOW()
                """,
                // INSERT parametreleri — sıra SQL ile birebir eşleşmeli
                mediaId,
                intOrNull(m, "idMal"),
                textOrNull(m, "type"),
                textOrNull(m, "format"),
                textOrNull(m, "status"),
                textOrNull(m, "source"),
                textOrNull(m, "countryOfOrigin"),
                m.path("isAdult").asBoolean(false),
                textOrNull(m, "hashtag"),
                intOrNull(m, "updatedAt"),
                intOrNull(m, "popularity"),
                intOrNull(m, "favourites"),
                intOrNull(m, "trending"),
                shortOrNull(m, "averageScore"),
                shortOrNull(m, "meanScore"),
                intOrNull(m, "episodes"),
                intOrNull(m, "duration"),
                intOrNull(m, "chapters"),
                intOrNull(m, "volumes"),
                textOrNull(m, "season"),
                intOrNull(m, "seasonYear"),
                intOrNull(m, "seasonInt"),
                textOrNull(m, "siteUrl"),
                m.path("title").path("romaji").asText(null),
                m.path("title").path("english").asText(null),
                m.path("title").path("native").asText(null),
                textOrNull(m, "description"),
                fuzzyDate(m, "startDate", "year"),
                fuzzyDate(m, "startDate", "month"),
                fuzzyDate(m, "startDate", "day"),
                fuzzyDate(m, "endDate", "year"),
                fuzzyDate(m, "endDate", "month"),
                fuzzyDate(m, "endDate", "day"),
                m.path("coverImage").path("extraLarge").asText(null),
                m.path("coverImage").path("large").asText(null),
                m.path("coverImage").path("medium").asText(null),
                m.path("coverImage").path("color").asText(null),
                textOrNull(m, "bannerImage"),
                m.path("trailer").path("id").asText(null),
                m.path("trailer").path("site").asText(null),
                m.path("trailer").path("thumbnail").asText(null)
        );
    }

    private void upsertSynonyms(int mediaId, JsonNode synonyms) {
        if (!synonyms.isArray()) return;
        jdbc.update("DELETE FROM media_synonyms WHERE media_id = ?", mediaId);
        for (JsonNode s : synonyms) {
            String value = s.asText(null);
            if (value == null || value.isBlank()) continue;
            jdbc.update("""
                    INSERT INTO media_synonyms (media_id, synonym)
                    VALUES (?, ?)
                    ON CONFLICT DO NOTHING
                    """, mediaId, value);
        }
    }

    private void upsertGenres(int mediaId, JsonNode genres) {
        if (!genres.isArray()) return;
        jdbc.update("DELETE FROM media_genres WHERE media_id = ?", mediaId);
        for (JsonNode g : genres) {
            String name = g.asText(null);
            if (name == null || name.isBlank()) continue;

            // Genre yoksa ekle
            jdbc.update("""
                    INSERT INTO genres (name) VALUES (?)
                    ON CONFLICT (name) DO NOTHING
                    """, name);

            // ID'yi al ve media ile ilişkilendir
            Integer genreId = jdbc.queryForObject(
                    "SELECT id FROM genres WHERE name = ?",
                    Integer.class, name
            );
            if (genreId == null) continue;

            jdbc.update("""
                    INSERT INTO media_genres (media_id, genre_id)
                    VALUES (?, ?)
                    ON CONFLICT DO NOTHING
                    """, mediaId, genreId);
        }
    }

    private void upsertTags(int mediaId, JsonNode tags) {
        if (!tags.isArray()) return;
        jdbc.update("DELETE FROM media_tags WHERE media_id = ?", mediaId);
        for (JsonNode t : tags) {
            int tagId = t.path("id").asInt();

            jdbc.update("""
                    INSERT INTO tags (id, name, description, category, is_adult)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name
                    """,
                    tagId,
                    t.path("name").asText(),
                    t.path("description").asText(null),
                    t.path("category").asText(null),
                    t.path("isAdult").asBoolean(false)
            );

            jdbc.update("""
                    INSERT INTO media_tags (media_id, tag_id, rank, is_general_spoiler, is_media_spoiler)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT DO NOTHING
                    """,
                    mediaId,
                    tagId,
                    (short) t.path("rank").asInt(0),
                    t.path("isGeneralSpoiler").asBoolean(false),
                    t.path("isMediaSpoiler").asBoolean(false)
            );
        }
    }

    private void upsertStudios(int mediaId, JsonNode edges) {
        if (!edges.isArray()) return;
        jdbc.update("DELETE FROM media_studios WHERE media_id = ?", mediaId);
        for (JsonNode edge : edges) {
            JsonNode node = edge.path("node");
            int studioId = node.path("id").asInt();

            jdbc.update("""
                    INSERT INTO studios (id, name, is_animation_studio, favourites, site_url)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET
                        name       = EXCLUDED.name,
                        favourites = EXCLUDED.favourites
                    """,
                    studioId,
                    node.path("name").asText(),
                    node.path("isAnimationStudio").asBoolean(false),
                    intOrNull(node, "favourites"),
                    node.path("siteUrl").asText(null)
            );

            jdbc.update("""
                    INSERT INTO media_studios (media_id, studio_id, is_main)
                    VALUES (?, ?, ?)
                    ON CONFLICT DO NOTHING
                    """,
                    mediaId, studioId, edge.path("isMain").asBoolean(false)
            );
        }
    }

    private void upsertExternalLinks(int mediaId, JsonNode links) {
        if (!links.isArray()) return;
        jdbc.update("DELETE FROM media_external_links WHERE media_id = ?", mediaId);
        for (JsonNode link : links) {
            jdbc.update("""
                    INSERT INTO media_external_links (id, media_id, url, site, site_id, type, language, color, icon)
                    VALUES (?, ?, ?, ?, ?, ?::external_link_type, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET url = EXCLUDED.url
                    """,
                    link.path("id").asInt(),
                    mediaId,
                    link.path("url").asText(null),
                    link.path("site").asText(),
                    intOrNull(link, "siteId"),
                    textOrNull(link, "type"),
                    link.path("language").asText(null),
                    link.path("color").asText(null),
                    link.path("icon").asText(null)
            );
        }
    }

    private void upsertRankings(int mediaId, JsonNode rankings) {
        if (!rankings.isArray()) return;
        jdbc.update("DELETE FROM media_rankings WHERE media_id = ?", mediaId);
        for (JsonNode r : rankings) {
            jdbc.update("""
                    INSERT INTO media_rankings (id, media_id, rank, type, format, year, season, all_time, context)
                    VALUES (?, ?, ?, ?::media_rank_type, ?::media_format, ?, ?::media_season, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET rank = EXCLUDED.rank
                    """,
                    r.path("id").asInt(),
                    mediaId,
                    r.path("rank").asInt(),
                    textOrNull(r, "type"),
                    textOrNull(r, "format"),
                    shortOrNull(r, "year"),
                    textOrNull(r, "season"),
                    r.path("allTime").asBoolean(false),
                    r.path("context").asText("")
            );
        }
    }

    private void upsertRelations(int mediaId, JsonNode edges) {
        if (!edges.isArray()) return;
        for (JsonNode edge : edges) {
            int relatedId = edge.path("node").path("id").asInt();
            String type   = edge.path("relationType").asText(null);
            if (type == null || relatedId == 0) continue;

            try {
                jdbc.update("""
                        INSERT INTO media_relations (media_id, related_id, relation_type)
                        VALUES (?, ?, ?::media_relation)
                        ON CONFLICT DO NOTHING
                        """, mediaId, relatedId, type);
            } catch (Exception e) {
                log.warn("Skipped relation type='{}' for media={}: {}", type, mediaId, e.getMessage());
            }
        }
    }

    private void upsertNextAiringEpisode(int mediaId, JsonNode airing) {
        if (airing.isMissingNode() || airing.isNull()) return;
        int id        = airing.path("id").asInt();
        int episode   = airing.path("episode").asInt();
        long airingAt = airing.path("airingAt").asLong();
        if (id == 0 || airingAt == 0) return;

        OffsetDateTime airingTime = OffsetDateTime.ofInstant(
                Instant.ofEpochSecond(airingAt), ZoneOffset.UTC);

        jdbc.update("""
                INSERT INTO airing_schedule (id, media_id, episode, airing_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET airing_at = EXCLUDED.airing_at
                """, id, mediaId, (short) episode, airingTime);
    }

    private void upsertStreamingEpisodes(int mediaId, JsonNode episodes) {
        if (!episodes.isArray()) return;
        jdbc.update("DELETE FROM streaming_episodes WHERE media_id = ?", mediaId);
        for (JsonNode ep : episodes) {
            jdbc.update("""
                    INSERT INTO streaming_episodes (media_id, title, thumbnail, url, site)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    mediaId,
                    ep.path("title").asText(null),
                    ep.path("thumbnail").asText(null),
                    ep.path("url").asText(null),
                    ep.path("site").asText(null)
            );
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Integer intOrNull(JsonNode node, String field) {
        JsonNode n = node.path(field);
        return (n.isNull() || n.isMissingNode()) ? null : n.asInt();
    }

    private Short shortOrNull(JsonNode node, String field) {
        JsonNode n = node.path(field);
        return (n.isNull() || n.isMissingNode()) ? null : (short) n.asInt();
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode n = node.path(field);
        return (n.isNull() || n.isMissingNode()) ? null : n.asText();
    }

    private Short fuzzyDate(JsonNode node, String dateField, String part) {
        JsonNode n = node.path(dateField).path(part);
        return (n.isNull() || n.isMissingNode()) ? null : (short) n.asInt();
    }
}