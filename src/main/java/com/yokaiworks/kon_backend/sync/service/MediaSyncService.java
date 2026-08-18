package com.yokaiworks.kon_backend.sync.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * AniList'ten gelen media JSON'unu DB'ye yazan servis.
 *
 * Robust tasarım:
 * - Her media için önce tüm veriyi parse et, sonra transaction içinde yaz
 * - Parse aşamasında hata olursa o media atlanır, diğerleri etkilenmez
 * - DB yazımında hata olursa transaction rollback — yarım veri kalmaz
 * - Hata loglama: hangi media, hangi aşamada, ne hatası
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MediaSyncService {

    private final JdbcTemplate jdbc;

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Bir sayfadaki tüm media listesini DB'ye yazar.
     * Her media bağımsız işlenir — biri başarısız olursa diğerleri etkilenmez.
     *
     * @return başarıyla yazılan kayıt sayısı
     */
    public int upsertMediaPage(JsonNode pageNode) {
        JsonNode mediaArray = pageNode.path("media");
        if (!mediaArray.isArray() || mediaArray.isEmpty()) return 0;

        int success = 0;
        for (JsonNode media : mediaArray) {
            if (upsertOneMedia(media)) success++;
        }
        return success;
    }

    /**
     * YENİ — Tek bir media node'unu parse edip DB'ye yazar.
     *
     * upsertMediaPage artık bu metodu döngü içinde çağırıyor (kod tekrarını
     * önlemek için). Ayrıca SyncScheduler'ın delta sync'i de artık bunu
     * doğrudan kullanıyor — eskiden delta sync, upsertMediaPage'in beklediği
     * "page{media[...]}" şeklini taklit etmeye çalışıyordu ve bu da
     * MEDIA_PAGE sorgusunun id filtresi desteklememesi yüzünden hep yanlış
     * medyayı çekiyordu. Artık MEDIA_BY_ID + bu metotla tek media doğrudan
     * işleniyor.
     *
     * @return yazma başarılıysa true
     */
    public boolean upsertOneMedia(JsonNode media) {
        int mediaId = media.path("id").asInt();
        if (mediaId == 0) return false;

        try {
            // 1. Veriyi parse et (DB'ye yazmadan)
            MediaData data = parseMedia(media);

            // 2. Transaction içinde yaz — hata olursa rollback
            writeMedia(data);
            return true;

        } catch (ParseException e) {
            log.warn("[MediaSync] Parse hatası media={}: {}", mediaId, e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("[MediaSync] DB yazım hatası media={}: {}", mediaId, e.getMessage());
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Parse — DB'ye yazmadan önce JSON'u Java objelerine çevir
    // -------------------------------------------------------------------------

    /**
     * JSON'u parse eder. DB ile iletişim yok.
     * Hata olursa ParseException fırlatır — media atlanır.
     */
    private MediaData parseMedia(JsonNode m) {
        int id = m.path("id").asInt();

        // Zorunlu alanlar kontrolü
        String type = textOrNull(m, "type");
        if (type == null) throw new ParseException("type null, media=" + id);

        return new MediaData(
                id,
                intOrNull(m, "idMal"),
                type,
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
                m.path("trailer").path("thumbnail").asText(null),
                parseSynonyms(m.path("synonyms")),
                parseGenres(m.path("genres")),
                parseTags(m.path("tags")),
                parseStudios(m.path("studios").path("edges")),
                parseExternalLinks(m.path("externalLinks")),
                parseRankings(m.path("rankings")),
                parseRelations(m.path("relations").path("edges")),
                parseAiring(m.path("nextAiringEpisode")),
                parseStreamingEpisodes(m.path("streamingEpisodes"))
        );
    }

    private List<String> parseSynonyms(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (!node.isArray()) return result;
        for (JsonNode s : node) {
            String val = s.asText(null);
            if (val != null && !val.isBlank()) result.add(val);
        }
        return result;
    }

    private List<String> parseGenres(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (!node.isArray()) return result;
        for (JsonNode g : node) {
            String val = g.asText(null);
            if (val != null && !val.isBlank()) result.add(val);
        }
        return result;
    }

    private List<TagData> parseTags(JsonNode node) {
        List<TagData> result = new ArrayList<>();
        if (!node.isArray()) return result;
        for (JsonNode t : node) {
            int tagId = t.path("id").asInt();
            if (tagId == 0) continue;
            result.add(new TagData(
                    tagId,
                    t.path("name").asText(),
                    t.path("description").asText(null),
                    t.path("category").asText(null),
                    t.path("isAdult").asBoolean(false),
                    (short) t.path("rank").asInt(0),
                    t.path("isGeneralSpoiler").asBoolean(false),
                    t.path("isMediaSpoiler").asBoolean(false)
            ));
        }
        return result;
    }

    private List<StudioData> parseStudios(JsonNode edges) {
        List<StudioData> result = new ArrayList<>();
        if (!edges.isArray()) return result;
        for (JsonNode edge : edges) {
            JsonNode node = edge.path("node");
            int studioId = node.path("id").asInt();
            if (studioId == 0) continue;
            result.add(new StudioData(
                    studioId,
                    node.path("name").asText(),
                    node.path("isAnimationStudio").asBoolean(false),
                    intOrNull(node, "favourites"),
                    node.path("siteUrl").asText(null),
                    edge.path("isMain").asBoolean(false)
            ));
        }
        return result;
    }

    private List<ExternalLinkData> parseExternalLinks(JsonNode node) {
        List<ExternalLinkData> result = new ArrayList<>();
        if (!node.isArray()) return result;
        for (JsonNode link : node) {
            int linkId = link.path("id").asInt();
            if (linkId == 0) continue;
            result.add(new ExternalLinkData(
                    linkId,
                    link.path("url").asText(null),
                    link.path("site").asText(),
                    intOrNull(link, "siteId"),
                    textOrNull(link, "type"),
                    link.path("language").asText(null),
                    link.path("color").asText(null),
                    link.path("icon").asText(null)
            ));
        }
        return result;
    }

    private List<RankingData> parseRankings(JsonNode node) {
        List<RankingData> result = new ArrayList<>();
        if (!node.isArray()) return result;
        for (JsonNode r : node) {
            int rankId = r.path("id").asInt();
            if (rankId == 0) continue;
            result.add(new RankingData(
                    rankId,
                    r.path("rank").asInt(),
                    textOrNull(r, "type"),
                    textOrNull(r, "format"),
                    shortOrNull(r, "year"),
                    textOrNull(r, "season"),
                    r.path("allTime").asBoolean(false),
                    r.path("context").asText("")
            ));
        }
        return result;
    }

    private List<RelationData> parseRelations(JsonNode edges) {
        List<RelationData> result = new ArrayList<>();
        if (!edges.isArray()) return result;
        for (JsonNode edge : edges) {
            int relatedId = edge.path("node").path("id").asInt();
            String type   = edge.path("relationType").asText(null);
            if (relatedId == 0 || type == null) continue;
            result.add(new RelationData(relatedId, type));
        }
        return result;
    }

    private AiringData parseAiring(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) return null;
        int id        = node.path("id").asInt();
        int episode   = node.path("episode").asInt();
        long airingAt = node.path("airingAt").asLong();
        if (id == 0 || airingAt == 0) return null;
        return new AiringData(id, episode, airingAt);
    }

    private List<StreamingEpisodeData> parseStreamingEpisodes(JsonNode node) {
        List<StreamingEpisodeData> result = new ArrayList<>();
        if (!node.isArray()) return result;
        for (JsonNode ep : node) {
            result.add(new StreamingEpisodeData(
                    ep.path("title").asText(null),
                    ep.path("thumbnail").asText(null),
                    ep.path("url").asText(null),
                    ep.path("site").asText(null)
            ));
        }
        return result;
    }

    // -------------------------------------------------------------------------
    // Write — transaction içinde DB'ye yaz
    // -------------------------------------------------------------------------

    @Transactional
    public void writeMedia(MediaData d) {
        upsertMediaRow(d);
        upsertSynonyms(d.id(), d.synonyms());
        upsertGenres(d.id(), d.genres());
        upsertTags(d.id(), d.tags());
        upsertStudios(d.id(), d.studios());
        upsertExternalLinks(d.id(), d.externalLinks());
        upsertRankings(d.id(), d.rankings());
        upsertRelations(d.id(), d.relations());
        upsertAiring(d.id(), d.airing());
        upsertStreamingEpisodes(d.id(), d.streamingEpisodes());

        // Media yazıldı — hemen sync_status kaydı aç
        // Karakter sync bu kaydı görerek kaldığı yerden devam edebilir
        jdbc.update("""
                INSERT INTO media_sync_status (media_id)
                VALUES (?)
                ON CONFLICT (media_id) DO NOTHING
                """, d.id());
    }

    private void upsertMediaRow(MediaData d) {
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
                d.id(), d.idMal(), d.type(), d.format(), d.status(), d.source(),
                d.countryOfOrigin(), d.isAdult(), d.hashtag(), d.anilistUpdatedAt(),
                d.popularity(), d.favourites(), d.trending(), d.averageScore(), d.meanScore(),
                d.episodes(), d.duration(), d.chapters(), d.volumes(),
                d.season(), d.seasonYear(), d.seasonInt(), d.siteUrl(),
                d.titleRomaji(), d.titleEnglish(), d.titleNative(), d.description(),
                d.startYear(), d.startMonth(), d.startDay(),
                d.endYear(), d.endMonth(), d.endDay(),
                d.coverExtraLarge(), d.coverLarge(), d.coverMedium(), d.coverColor(),
                d.bannerImage(), d.trailerId(), d.trailerSite(), d.trailerThumbnail()
        );
    }

    private void upsertSynonyms(int mediaId, List<String> synonyms) {
        jdbc.update("DELETE FROM media_synonyms WHERE media_id = ?", mediaId);
        for (String val : synonyms) {
            jdbc.update("""
                    INSERT INTO media_synonyms (media_id, synonym) VALUES (?, ?)
                    ON CONFLICT DO NOTHING
                    """, mediaId, val);
        }
    }

    private void upsertGenres(int mediaId, List<String> genres) {
        jdbc.update("DELETE FROM media_genres WHERE media_id = ?", mediaId);
        for (String name : genres) {
            jdbc.update("INSERT INTO genres (name) VALUES (?) ON CONFLICT (name) DO NOTHING", name);
            Integer genreId = jdbc.queryForObject(
                    "SELECT id FROM genres WHERE name = ?", Integer.class, name);
            if (genreId == null) continue;
            jdbc.update("""
                    INSERT INTO media_genres (media_id, genre_id) VALUES (?, ?)
                    ON CONFLICT DO NOTHING
                    """, mediaId, genreId);
        }
    }

    private void upsertTags(int mediaId, List<TagData> tags) {
        jdbc.update("DELETE FROM media_tags WHERE media_id = ?", mediaId);
        for (TagData t : tags) {
            jdbc.update("""
                    INSERT INTO tags (id, name, description, category, is_adult)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name
                    """, t.id(), t.name(), t.description(), t.category(), t.isAdult());
            jdbc.update("""
                    INSERT INTO media_tags (media_id, tag_id, rank, is_general_spoiler, is_media_spoiler)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT DO NOTHING
                    """, mediaId, t.id(), t.rank(), t.isGeneralSpoiler(), t.isMediaSpoiler());
        }
    }

    private void upsertStudios(int mediaId, List<StudioData> studios) {
        jdbc.update("DELETE FROM media_studios WHERE media_id = ?", mediaId);
        for (StudioData s : studios) {
            jdbc.update("""
                    INSERT INTO studios (id, name, is_animation_studio, favourites, site_url)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, favourites = EXCLUDED.favourites
                    """, s.id(), s.name(), s.isAnimationStudio(), s.favourites(), s.siteUrl());
            jdbc.update("""
                    INSERT INTO media_studios (media_id, studio_id, is_main) VALUES (?, ?, ?)
                    ON CONFLICT DO NOTHING
                    """, mediaId, s.id(), s.isMain());
        }
    }

    private void upsertExternalLinks(int mediaId, List<ExternalLinkData> links) {
        jdbc.update("DELETE FROM media_external_links WHERE media_id = ?", mediaId);
        for (ExternalLinkData l : links) {
            jdbc.update("""
                    INSERT INTO media_external_links (id, media_id, url, site, site_id, type, language, color, icon)
                    VALUES (?, ?, ?, ?, ?, ?::external_link_type, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET url = EXCLUDED.url
                    """, l.id(), mediaId, l.url(), l.site(), l.siteId(),
                    l.type(), l.language(), l.color(), l.icon());
        }
    }

    private void upsertRankings(int mediaId, List<RankingData> rankings) {
        jdbc.update("DELETE FROM media_rankings WHERE media_id = ?", mediaId);
        for (RankingData r : rankings) {
            jdbc.update("""
                    INSERT INTO media_rankings (id, media_id, rank, type, format, year, season, all_time, context)
                    VALUES (?, ?, ?, ?::media_rank_type, ?::media_format, ?, ?::media_season, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET rank = EXCLUDED.rank
                    """, r.id(), mediaId, r.rank(), r.type(), r.format(),
                    r.year(), r.season(), r.allTime(), r.context());
        }
    }

    private void upsertRelations(int mediaId, List<RelationData> relations) {
        for (RelationData r : relations) {
            try {
                jdbc.update("""
                        INSERT INTO media_relations (media_id, related_id, relation_type)
                        VALUES (?, ?, ?::media_relation)
                        ON CONFLICT DO NOTHING
                        """, mediaId, r.relatedId(), r.type());
            } catch (Exception e) {
                // FK ihlali — related media henüz DB'de yok, atla
                log.debug("[MediaSync] Relation atlandı media={} related={}: {}",
                        mediaId, r.relatedId(), e.getMessage());
            }
        }
    }

    private void upsertAiring(int mediaId, AiringData airing) {
        if (airing == null) return;
        OffsetDateTime airingTime = OffsetDateTime.ofInstant(
                Instant.ofEpochSecond(airing.airingAt()), ZoneOffset.UTC);
        jdbc.update("""
                INSERT INTO airing_schedule (id, media_id, episode, airing_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET airing_at = EXCLUDED.airing_at
                """, airing.id(), mediaId, (short) airing.episode(), airingTime);
    }

    private void upsertStreamingEpisodes(int mediaId, List<StreamingEpisodeData> episodes) {
        jdbc.update("DELETE FROM streaming_episodes WHERE media_id = ?", mediaId);
        for (StreamingEpisodeData ep : episodes) {
            jdbc.update("""
                    INSERT INTO streaming_episodes (media_id, title, thumbnail, url, site)
                    VALUES (?, ?, ?, ?, ?)
                    """, mediaId, ep.title(), ep.thumbnail(), ep.url(), ep.site());
        }
    }

    // -------------------------------------------------------------------------
    // Data records — parse aşamasında kullanılır
    // -------------------------------------------------------------------------

    public record MediaData(
            int id, Integer idMal, String type, String format, String status, String source,
            String countryOfOrigin, boolean isAdult, String hashtag, Integer anilistUpdatedAt,
            Integer popularity, Integer favourites, Integer trending,
            Short averageScore, Short meanScore,
            Integer episodes, Integer duration, Integer chapters, Integer volumes,
            String season, Integer seasonYear, Integer seasonInt, String siteUrl,
            String titleRomaji, String titleEnglish, String titleNative, String description,
            Short startYear, Short startMonth, Short startDay,
            Short endYear, Short endMonth, Short endDay,
            String coverExtraLarge, String coverLarge, String coverMedium, String coverColor,
            String bannerImage, String trailerId, String trailerSite, String trailerThumbnail,
            List<String> synonyms, List<String> genres, List<TagData> tags,
            List<StudioData> studios, List<ExternalLinkData> externalLinks,
            List<RankingData> rankings, List<RelationData> relations,
            AiringData airing, List<StreamingEpisodeData> streamingEpisodes
    ) {}

    private record TagData(int id, String name, String description, String category,
                           boolean isAdult, short rank,
                           boolean isGeneralSpoiler, boolean isMediaSpoiler) {}

    private record StudioData(int id, String name, boolean isAnimationStudio,
                              Integer favourites, String siteUrl, boolean isMain) {}

    private record ExternalLinkData(int id, String url, String site, Integer siteId,
                                    String type, String language, String color, String icon) {}

    private record RankingData(int id, int rank, String type, String format,
                               Short year, String season, boolean allTime, String context) {}

    private record RelationData(int relatedId, String type) {}

    private record AiringData(int id, int episode, long airingAt) {}

    private record StreamingEpisodeData(String title, String thumbnail, String url, String site) {}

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

    public static class ParseException extends RuntimeException {
        public ParseException(String message) { super(message); }
    }
}