package com.yokaiworks.kon_backend.list.repository.concretes;

import com.yokaiworks.kon_backend.list.model.entity.UserMediaEntry;
import com.yokaiworks.kon_backend.list.repository.abstracts.MediaListRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcMediaListRepository implements MediaListRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<UserMediaEntry> entryMapper = (rs, rn) -> new UserMediaEntry(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getInt("media_id"),
            rs.getString("status"),
            rs.getBigDecimal("score"),
            rs.getInt("progress"),
            rs.getInt("progress_volumes"),
            rs.getInt("repeat_count"),
            rs.getString("notes"),
            rs.getBoolean("is_private"),
            rs.getObject("started_at", LocalDate.class),
            rs.getObject("finished_at", LocalDate.class),
            rs.getObject("created_at", java.time.OffsetDateTime.class),
            rs.getObject("updated_at", java.time.OffsetDateTime.class)
    );

    private String resolveSingleStatus(String status, String type) {
        if (status == null || status.isBlank()) return null;
        String upper = status.trim().toUpperCase();
        boolean isManga = type != null && "MANGA".equalsIgnoreCase(type.trim());

        return switch (upper) {
            case "CURRENT", "WATCHING", "READING" -> isManga ? "READING" : "WATCHING";
            case "PLANNING", "PLAN_TO_WATCH", "PLAN_TO_READ" -> isManga ? "PLAN_TO_READ" : "PLAN_TO_WATCH";
            case "REPEATING", "REWATCHING", "REREADING" -> isManga ? "REREADING" : "REWATCHING";
            case "COMPLETED" -> "COMPLETED";
            case "PAUSED" -> "PAUSED";
            case "DROPPED" -> "DROPPED";
            default -> upper;
        };
    }

    private java.util.List<String> resolveStatusList(String status, String type) {
        if (status == null || status.isBlank()) return java.util.List.of();
        String upper = status.trim().toUpperCase();
        boolean isManga = "MANGA".equalsIgnoreCase(type != null ? type.trim() : "");
        boolean isAnime = "ANIME".equalsIgnoreCase(type != null ? type.trim() : "");

        return switch (upper) {
            case "CURRENT" -> {
                if (isManga) yield java.util.List.of("READING");
                if (isAnime) yield java.util.List.of("WATCHING");
                yield java.util.List.of("WATCHING", "READING");
            }
            case "PLANNING" -> {
                if (isManga) yield java.util.List.of("PLAN_TO_READ");
                if (isAnime) yield java.util.List.of("PLAN_TO_WATCH");
                yield java.util.List.of("PLAN_TO_WATCH", "PLAN_TO_READ");
            }
            case "REPEATING" -> {
                if (isManga) yield java.util.List.of("REREADING");
                if (isAnime) yield java.util.List.of("REWATCHING");
                yield java.util.List.of("REWATCHING", "REREADING");
            }
            default -> java.util.List.of(resolveSingleStatus(upper, type));
        };
    }

    // -------------------------------------------------------------------------
    // Standart liste — username bazlı
    // -------------------------------------------------------------------------

    @Override
    public List<UserMediaEntry> findByUsername(String username, String status,
                                               String type, boolean includePrivate, int limit, int offset) {
        StringBuilder sql = new StringBuilder("""
                SELECT ume.* FROM user_media_entries ume
                JOIN users u ON ume.user_id = u.id
                JOIN media m ON ume.media_id = m.id
                WHERE LOWER(u.username) = LOWER(?)
                """);
        var params = new java.util.ArrayList<>();
        params.add(username);

        if (!includePrivate) {
            sql.append(" AND ume.is_private = false");
        }

        java.util.List<String> validStatuses = resolveStatusList(status, type);
        if (!validStatuses.isEmpty()) {
            sql.append(" AND ume.status IN (");
            for (int i = 0; i < validStatuses.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?::media_list_status");
                params.add(validStatuses.get(i));
            }
            sql.append(")");
        }
        if (type != null && !type.isBlank()) {
            sql.append(" AND m.type = ?::media_type");
            params.add(type.toUpperCase());
        }

        sql.append(" ORDER BY ume.updated_at DESC LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);

        return jdbc.query(sql.toString(), entryMapper, params.toArray());
    }

    @Override
    public int countByUsername(String username, String status, String type, boolean includePrivate) {
        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*) FROM user_media_entries ume
                JOIN users u ON ume.user_id = u.id
                JOIN media m ON ume.media_id = m.id
                WHERE LOWER(u.username) = LOWER(?)
                """);
        var params = new java.util.ArrayList<>();
        params.add(username);

        if (!includePrivate) {
            sql.append(" AND ume.is_private = false");
        }

        java.util.List<String> validStatuses = resolveStatusList(status, type);
        if (!validStatuses.isEmpty()) {
            sql.append(" AND ume.status IN (");
            for (int i = 0; i < validStatuses.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?::media_list_status");
                params.add(validStatuses.get(i));
            }
            sql.append(")");
        }
        if (type != null && !type.isBlank()) {
            sql.append(" AND m.type = ?::media_type");
            params.add(type.toUpperCase());
        }

        Integer count = jdbc.queryForObject(sql.toString(), Integer.class, params.toArray());
        return count != null ? count : 0;
    }

    // -------------------------------------------------------------------------
    // Standart liste — userId bazlı (internal, private dahil)
    // -------------------------------------------------------------------------

    @Override
    public List<UserMediaEntry> findByUserId(Long userId, String status, int limit, int offset) {
        java.util.List<String> validStatuses = resolveStatusList(status, null);
        if (!validStatuses.isEmpty()) {
            StringBuilder sql = new StringBuilder("SELECT * FROM user_media_entries WHERE user_id = ? AND status IN (");
            var params = new java.util.ArrayList<>();
            params.add(userId);
            for (int i = 0; i < validStatuses.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?::media_list_status");
                params.add(validStatuses.get(i));
            }
            sql.append(") ORDER BY updated_at DESC LIMIT ? OFFSET ?");
            params.add(limit);
            params.add(offset);
            return jdbc.query(sql.toString(), entryMapper, params.toArray());
        }
        return jdbc.query("""
                SELECT * FROM user_media_entries
                WHERE user_id = ?
                ORDER BY updated_at DESC LIMIT ? OFFSET ?
                """, entryMapper, userId, limit, offset);
    }

    @Override
    public int countByUserId(Long userId, String status) {
        java.util.List<String> validStatuses = resolveStatusList(status, null);
        if (!validStatuses.isEmpty()) {
            StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM user_media_entries WHERE user_id = ? AND status IN (");
            var params = new java.util.ArrayList<>();
            params.add(userId);
            for (int i = 0; i < validStatuses.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?::media_list_status");
                params.add(validStatuses.get(i));
            }
            sql.append(")");
            Integer count = jdbc.queryForObject(sql.toString(), Integer.class, params.toArray());
            return count != null ? count : 0;
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_media_entries WHERE user_id = ?",
                Integer.class, userId);
        return count != null ? count : 0;
    }

    @Override
    public Optional<UserMediaEntry> findByUserAndMedia(Long userId, int mediaId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM user_media_entries WHERE user_id = ? AND media_id = ?",
                    entryMapper, userId, mediaId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public UserMediaEntry upsertEntry(Long userId, int mediaId, String status,
                                      BigDecimal score, Integer progress, Integer progressVolumes,
                                      String notes, Boolean isPrivate, Integer repeatCount,
                                      LocalDate startedAt, LocalDate finishedAt) {
        String mappedStatus = resolveSingleStatus(status, null);
        jdbc.update("""
                INSERT INTO user_media_entries
                    (user_id, media_id, status, score, progress, progress_volumes,
                     notes, is_private, repeat_count, started_at, finished_at)
                VALUES (?, ?, ?::media_list_status, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (user_id, media_id) DO UPDATE SET
                    status           = EXCLUDED.status,
                    score            = COALESCE(EXCLUDED.score, user_media_entries.score),
                    progress         = COALESCE(EXCLUDED.progress, user_media_entries.progress),
                    progress_volumes = COALESCE(EXCLUDED.progress_volumes, user_media_entries.progress_volumes),
                    notes            = COALESCE(EXCLUDED.notes, user_media_entries.notes),
                    is_private       = COALESCE(EXCLUDED.is_private, user_media_entries.is_private),
                    repeat_count     = COALESCE(EXCLUDED.repeat_count, user_media_entries.repeat_count),
                    started_at       = COALESCE(EXCLUDED.started_at, user_media_entries.started_at),
                    finished_at      = COALESCE(EXCLUDED.finished_at, user_media_entries.finished_at),
                    updated_at       = NOW()
                """,
                userId, mediaId, mappedStatus, score,
                progress        != null ? progress        : 0,
                progressVolumes != null ? progressVolumes : 0,
                notes,
                isPrivate       != null ? isPrivate       : false,
                repeatCount     != null ? repeatCount     : 0,
                startedAt, finishedAt
        );
        return findByUserAndMedia(userId, mediaId).orElseThrow();
    }

    @Override
    public void deleteEntry(Long userId, int mediaId) {
        jdbc.update("DELETE FROM user_media_entries WHERE user_id = ? AND media_id = ?",
                userId, mediaId);
    }

    // -------------------------------------------------------------------------
    // Custom listeler
    // -------------------------------------------------------------------------

    @Override
    public List<CustomListData> findCustomListsByUsername(String username, boolean includePrivate) {
        String sql = """
                SELECT cl.*, u.username AS owner_username,
                       COUNT(cle.media_id) AS entry_count
                FROM custom_lists cl
                JOIN users u ON cl.user_id = u.id
                LEFT JOIN custom_list_entries cle ON cl.id = cle.list_id
                WHERE LOWER(u.username) = LOWER(?)
                """ + (includePrivate ? "" : " AND cl.is_public = true ") + """
                GROUP BY cl.id, u.username
                ORDER BY cl.updated_at DESC
                """;
        return jdbc.query(sql, customListMapper(), username);
    }

    @Override
    public List<CustomListData> findCustomListsByUserId(Long userId, boolean includePrivate) {
        String sql = """
                SELECT cl.*, u.username AS owner_username,
                       COUNT(cle.media_id) AS entry_count
                FROM custom_lists cl
                JOIN users u ON cl.user_id = u.id
                LEFT JOIN custom_list_entries cle ON cl.id = cle.list_id
                WHERE cl.user_id = ?
                """ + (includePrivate ? "" : " AND cl.is_public = true ") + """
                GROUP BY cl.id, u.username
                ORDER BY cl.updated_at DESC
                """;
        return jdbc.query(sql, customListMapper(), userId);
    }

    @Override
    public Optional<CustomListData> findCustomListById(Long listId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject("""
                    SELECT cl.*, u.username AS owner_username,
                           COUNT(cle.media_id) AS entry_count
                    FROM custom_lists cl
                    JOIN users u ON cl.user_id = u.id
                    LEFT JOIN custom_list_entries cle ON cl.id = cle.list_id
                    WHERE cl.id = ?
                    GROUP BY cl.id, u.username
                    """, customListMapper(), listId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<CustomListData> findCustomListByUsernameAndSlug(String username, String slug) {
        try {
            return Optional.ofNullable(jdbc.queryForObject("""
                    SELECT cl.*, u.username AS owner_username,
                           COUNT(cle.media_id) AS entry_count
                    FROM custom_lists cl
                    JOIN users u ON cl.user_id = u.id
                    LEFT JOIN custom_list_entries cle ON cl.id = cle.list_id
                    WHERE LOWER(u.username) = LOWER(?) AND cl.slug = ?
                    GROUP BY cl.id, u.username
                    """, customListMapper(), username, slug));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Long createCustomList(Long userId, String name, String slug, String description,
                                 boolean isPublic, String coverImageUrl) {
        return jdbc.queryForObject("""
                INSERT INTO custom_lists (user_id, name, slug, description, is_public, cover_image_url)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, userId, name, slug, description, isPublic, coverImageUrl);
    }

    @Override
    public void updateCustomList(Long listId, String name, String slug, String description,
                                 boolean isPublic, String coverImageUrl) {
        jdbc.update("""
                UPDATE custom_lists SET
                    name            = COALESCE(?, name),
                    slug            = COALESCE(?, slug),
                    description     = COALESCE(?, description),
                    is_public       = ?,
                    cover_image_url = COALESCE(?, cover_image_url),
                    updated_at      = NOW()
                WHERE id = ?
                """, name, slug, description, isPublic, coverImageUrl, listId);
    }

    @Override
    public void deleteCustomList(Long listId) {
        jdbc.update("DELETE FROM custom_lists WHERE id = ?", listId);
    }

    @Override
    public boolean slugExistsForUser(Long userId, String slug, Long excludeListId) {
        if (excludeListId == null) {
            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM custom_lists WHERE user_id = ? AND slug = ?",
                    Integer.class, userId, slug);
            return count != null && count > 0;
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM custom_lists WHERE user_id = ? AND slug = ? AND id != ?",
                Integer.class, userId, slug, excludeListId);
        return count != null && count > 0;
    }

    @Override
    public List<CustomListEntryData> findEntriesByListId(Long listId, int limit, int offset) {
        return jdbc.query("""
                SELECT cle.media_id, cle.note,
                       m.title_romaji, m.title_english,
                       m.cover_image_medium, m.cover_color,
                       m.type, m.format, m.status
                FROM custom_list_entries cle
                JOIN media m ON cle.media_id = m.id
                WHERE cle.list_id = ?
                ORDER BY cle.added_at DESC
                LIMIT ? OFFSET ?
                """,
                (rs, rn) -> new CustomListEntryData(
                        rs.getInt("media_id"), rs.getString("note"),
                        rs.getString("title_romaji"), rs.getString("title_english"),
                        rs.getString("cover_image_medium"), rs.getString("cover_color"),
                        rs.getString("type"), rs.getString("format"), rs.getString("status")
                ), listId, limit, offset);
    }

    @Override
    public int countEntriesByListId(Long listId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM custom_list_entries WHERE list_id = ?",
                Integer.class, listId);
        return count != null ? count : 0;
    }

    @Override
    public void addToCustomList(Long listId, int mediaId, String note) {
        jdbc.update("""
                INSERT INTO custom_list_entries (list_id, media_id, note)
                VALUES (?, ?, ?)
                ON CONFLICT (list_id, media_id) DO UPDATE SET note = EXCLUDED.note
                """, listId, mediaId, note);
    }

    @Override
    public void removeFromCustomList(Long listId, int mediaId) {
        jdbc.update("DELETE FROM custom_list_entries WHERE list_id = ? AND media_id = ?",
                listId, mediaId);
    }

    @Override
    public List<ReactionData> findReactionsByListId(Long listId) {
        return jdbc.query("""
                SELECT emoji, COUNT(*) as count, MIN(user_id) as user_id
                FROM list_reactions WHERE list_id = ?
                GROUP BY emoji ORDER BY count DESC
                """,
                (rs, rn) -> new ReactionData(
                        rs.getString("emoji"),
                        rs.getInt("count"),
                        rs.getLong("user_id")
                ), listId);
    }

    @Override
    public void upsertReaction(Long listId, Long userId, String emoji) {
        jdbc.update("""
                INSERT INTO list_reactions (list_id, user_id, emoji)
                VALUES (?, ?, ?)
                ON CONFLICT (list_id, user_id) DO UPDATE SET emoji = EXCLUDED.emoji
                """, listId, userId, emoji);
    }

    @Override
    public void deleteReaction(Long listId, Long userId) {
        jdbc.update("DELETE FROM list_reactions WHERE list_id = ? AND user_id = ?",
                listId, userId);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private RowMapper<CustomListData> customListMapper() {
        return (rs, rn) -> new CustomListData(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("owner_username"),
                rs.getString("name"),
                rs.getString("slug"),
                rs.getString("description"),
                rs.getBoolean("is_public"),
                rs.getString("cover_image_url"),
                rs.getInt("entry_count"),
                rs.getObject("created_at", java.time.OffsetDateTime.class),
                rs.getObject("updated_at", java.time.OffsetDateTime.class)
        );
    }
}