package com.yokaiworks.kon_backend.media.repository.concretes;

import com.yokaiworks.kon_backend.media.model.dto.MediaFilterDto;
import com.yokaiworks.kon_backend.media.model.entity.Media;
import com.yokaiworks.kon_backend.media.repository.abstracts.MediaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcMediaRepository implements MediaRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<Media> mediaMapper = (rs, rowNum) -> new Media(
            rs.getInt("id"),
            rs.getObject("id_mal", Integer.class),
            rs.getString("type"),
            rs.getString("format"),
            rs.getString("status"),
            rs.getString("source"),
            rs.getString("country_of_origin"),
            rs.getBoolean("is_adult"),
            rs.getString("hashtag"),
            rs.getString("title_romaji"),
            rs.getString("title_english"),
            rs.getString("title_native"),
            rs.getString("description"),
            rs.getString("cover_image_extra_large"),
            rs.getString("cover_image_large"),
            rs.getString("cover_image_medium"),
            rs.getString("cover_color"),
            rs.getString("banner_image"),
            rs.getString("trailer_id"),
            rs.getString("trailer_site"),
            rs.getString("trailer_thumbnail"),
            rs.getObject("episodes", Integer.class),
            rs.getObject("duration", Integer.class),
            rs.getString("season"),
            rs.getObject("season_year", Integer.class),
            rs.getObject("season_int", Integer.class),
            rs.getObject("chapters", Integer.class),
            rs.getObject("volumes", Integer.class),
            rs.getObject("start_year", Integer.class),
            rs.getObject("start_month", Integer.class),
            rs.getObject("start_day", Integer.class),
            rs.getObject("end_year", Integer.class),
            rs.getObject("end_month", Integer.class),
            rs.getObject("end_day", Integer.class),
            rs.getObject("average_score", Integer.class),
            rs.getObject("mean_score", Integer.class),
            rs.getBigDecimal("mal_score") != null
                    ? rs.getBigDecimal("mal_score").doubleValue()
                    : null,
            rs.getObject("mal_scored_by", Integer.class),
            rs.getObject("popularity", Integer.class),
            rs.getObject("favourites", Integer.class),
            rs.getObject("trending", Integer.class),
            rs.getString("site_url"),
            rs.getObject("anilist_updated_at", Integer.class),
            rs.getObject("synced_at", java.time.OffsetDateTime.class)
    );

    @Override
    public List<Media> findAll(MediaFilterDto filter) {
        var sql   = new StringBuilder("SELECT * FROM media WHERE 1=1");
        var params = new ArrayList<>();

        applyFilters(sql, params, filter);

        sql.append(" ORDER BY ").append(resolveSortColumn(filter.sort()));
        sql.append(" LIMIT ? OFFSET ?");
        params.add(filter.perPage());
        params.add(filter.offset());

        return jdbc.query(sql.toString(), mediaMapper, params.toArray());
    }

    @Override
    public int countAll(MediaFilterDto filter) {
        var sql    = new StringBuilder("SELECT COUNT(*) FROM media WHERE 1=1");
        var params = new ArrayList<>();

        applyFilters(sql, params, filter);

        Integer count = jdbc.queryForObject(sql.toString(), Integer.class, params.toArray());
        return count != null ? count : 0;
    }

    @Override
    public Optional<Media> findById(int id) {
        try {
            return Optional.ofNullable(
                    jdbc.queryForObject("SELECT * FROM media WHERE id = ?", mediaMapper, id)
            );
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<String> findGenresByMediaId(int mediaId) {
        return jdbc.queryForList("""
                SELECT g.name FROM genres g
                JOIN media_genres mg ON g.id = mg.genre_id
                WHERE mg.media_id = ?
                ORDER BY g.name
                """, String.class, mediaId);
    }

    @Override
    public List<String> findAllGenres() {
        return jdbc.queryForList("SELECT name FROM genres ORDER BY name ASC", String.class);
    }

    @Override
    public List<MediaTagData> findTagsByMediaId(int mediaId) {
        return jdbc.query("""
                SELECT t.id, t.name, t.category,
                       mt.rank, mt.is_general_spoiler, mt.is_media_spoiler
                FROM tags t
                JOIN media_tags mt ON t.id = mt.tag_id
                WHERE mt.media_id = ?
                ORDER BY mt.rank DESC
                """,
                (rs, rn) -> new MediaTagData(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("category"),
                        rs.getInt("rank"),
                        rs.getBoolean("is_general_spoiler"),
                        rs.getBoolean("is_media_spoiler")
                ), mediaId);
    }

    @Override
    public List<MediaStudioData> findStudiosByMediaId(int mediaId) {
        return jdbc.query("""
                SELECT s.id, s.name, ms.is_main, s.is_animation_studio
                FROM studios s
                JOIN media_studios ms ON s.id = ms.studio_id
                WHERE ms.media_id = ?
                ORDER BY ms.is_main DESC, s.name
                """,
                (rs, rn) -> new MediaStudioData(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getBoolean("is_main"),
                        rs.getBoolean("is_animation_studio")
                ), mediaId);
    }

    @Override
    public List<MediaExternalLinkData> findExternalLinksByMediaId(int mediaId) {
        return jdbc.query("""
                SELECT site, url, type::text, language, icon, color
                FROM media_external_links
                WHERE media_id = ?
                ORDER BY type, site
                """,
                (rs, rn) -> new MediaExternalLinkData(
                        rs.getString("site"),
                        rs.getString("url"),
                        rs.getString("type"),
                        rs.getString("language"),
                        rs.getString("icon"),
                        rs.getString("color")
                ), mediaId);
    }

    @Override
    public List<MediaRankingData> findRankingsByMediaId(int mediaId) {
        return jdbc.query("""
                SELECT rank, type::text, context, all_time, year, season::text
                FROM media_rankings
                WHERE media_id = ?
                ORDER BY all_time DESC, rank ASC
                """,
                (rs, rn) -> new MediaRankingData(
                        rs.getInt("rank"),
                        rs.getString("type"),
                        rs.getString("context"),
                        rs.getBoolean("all_time"),
                        rs.getObject("year", Integer.class),
                        rs.getString("season")
                ), mediaId);
    }

    @Override
    public List<MediaRelationData> findRelationsByMediaId(int mediaId) {
        return jdbc.query("""
                SELECT related_id, relation_type::text
                FROM media_relations
                WHERE media_id = ?
                """,
                (rs, rn) -> new MediaRelationData(
                        rs.getInt("related_id"),
                        rs.getString("relation_type")
                ), mediaId);
    }

    @Override
    public Optional<AiringData> findNextAiringByMediaId(int mediaId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject("""
                    SELECT episode,
                           EXTRACT(EPOCH FROM airing_at)::bigint AS airing_at
                    FROM airing_schedule
                    WHERE media_id = ?
                    ORDER BY airing_at ASC
                    LIMIT 1
                    """,
                    (rs, rn) -> new AiringData(
                            rs.getInt("episode"),
                            rs.getLong("airing_at")
                    ), mediaId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    /**
     * Dinamik WHERE koşullarını ekler.
     * Tüm değerler PreparedStatement parametresi olarak geçirilir — SQL injection yok.
     */
    private void applyFilters(StringBuilder sql, List<Object> params, MediaFilterDto filter) {
        if (filter.type() != null) {
            sql.append(" AND type = ?::media_type");
            params.add(filter.type().toUpperCase());
        }

        if (filter.format() != null) {
            sql.append(" AND format = ?::media_format");
            params.add(filter.format().toUpperCase());
        }

        if (filter.status() != null) {
            sql.append(" AND status = ?::media_status");
            params.add(filter.status().toUpperCase());
        }

        if (filter.season() != null) {
            sql.append(" AND season = ?::media_season");
            params.add(filter.season().toUpperCase());
        }

        if (filter.seasonYear() != null) {
            sql.append(" AND season_year = ?");
            params.add(filter.seasonYear());
        }

        if (filter.genre() != null && !filter.genre().isBlank()) {
            sql.append("""
                     AND id IN (
                         SELECT mg.media_id FROM media_genres mg
                         JOIN genres g ON mg.genre_id = g.id
                         WHERE LOWER(g.name) = LOWER(?)
                     )
                    """);
            params.add(filter.genre());
        }

        if (filter.search() != null && !filter.search().isBlank()) {
            // FTS ile başlık arama
            sql.append("""
                     AND (
                         LOWER(title_romaji)  LIKE LOWER(?) OR
                         LOWER(title_english) LIKE LOWER(?) OR
                         LOWER(title_native)  LIKE LOWER(?)
                     )
                    """);
            String pattern = "%" + filter.search().trim() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }

        // Adult içerik varsayılan olarak gizlenir
        sql.append(" AND is_adult = false");
    }

    /**
     * Sort parametresini güvenli SQL ORDER BY ifadesine çevirir.
     * Whitelist — bilinmeyen değer default'a düşer.
     * Kullanıcı girdisi doğrudan SQL'e yansımaz.
     */
    private String resolveSortColumn(String sort) {
        if (sort == null) return "popularity DESC NULLS LAST";
        return switch (sort.toUpperCase()) {
            case "SCORE"      -> "average_score DESC NULLS LAST";
            case "POPULARITY" -> "popularity DESC NULLS LAST";
            case "TRENDING"   -> "trending DESC NULLS LAST";
            case "TITLE"      -> "title_romaji ASC NULLS LAST";
            case "START_DATE" -> "start_year DESC NULLS LAST, start_month DESC NULLS LAST";
            default           -> "popularity DESC NULLS LAST";
        };
    }
}