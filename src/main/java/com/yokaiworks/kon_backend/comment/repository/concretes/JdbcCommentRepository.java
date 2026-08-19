package com.yokaiworks.kon_backend.comment.repository.concretes;

import com.yokaiworks.kon_backend.comment.model.entity.MediaRating;
import com.yokaiworks.kon_backend.comment.repository.abstracts.CommentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcCommentRepository implements CommentRepository {

    private final JdbcTemplate jdbc;

    // RowMapper — viewerUserId'ye göre userLike alanını doldurur
    private RowMapper<CommentData> commentMapper(Long viewerUserId) {
        return (rs, rn) -> new CommentData(
                rs.getLong("id"),
                rs.getInt("media_id"),
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("avatar_url"),
                rs.getObject("parent_id", Long.class),
                rs.getBoolean("is_deleted") ? "[silindi]" : rs.getString("body"),
                rs.getBoolean("is_spoiler"),
                rs.getBoolean("is_edited"),
                rs.getBoolean("is_deleted"),
                rs.getInt("like_count"),
                rs.getInt("dislike_count"),
                viewerUserId != null ? rs.getObject("user_like", Boolean.class) : null,
                rs.getObject("created_at", java.time.OffsetDateTime.class),
                rs.getObject("updated_at", java.time.OffsetDateTime.class)
        );
    }

    /**
     * Yorumları çeken base SQL.
     * viewerUserId varsa kullanıcının beğeni durumu da gelir.
     */
    private String commentSql(Long viewerUserId) {
        String userLikeSelect = viewerUserId != null
                ? "cl_viewer.is_like AS user_like"
                : "NULL::boolean AS user_like";

        String userLikeJoin = viewerUserId != null
                ? "LEFT JOIN comment_likes cl_viewer ON cl_viewer.comment_id = mc.id AND cl_viewer.user_id = ?"
                : "";

        return """
                SELECT mc.*,
                       u.username, u.avatar_url,
                       COUNT(cl_like.comment_id) FILTER (WHERE cl_like.is_like = true)  AS like_count,
                       COUNT(cl_like.comment_id) FILTER (WHERE cl_like.is_like = false) AS dislike_count,
                       %s
                FROM media_comments mc
                JOIN users u ON mc.user_id = u.id
                LEFT JOIN comment_likes cl_like ON cl_like.comment_id = mc.id
                %s
                """.formatted(userLikeSelect, userLikeJoin);
    }

    // -------------------------------------------------------------------------
    // Yorumlar
    // -------------------------------------------------------------------------

    @Override
    public List<CommentData> findByMediaId(int mediaId, int limit, int offset, Long viewerUserId) {
        String sql = commentSql(viewerUserId) + """
                WHERE mc.media_id = ? AND mc.parent_id IS NULL
                GROUP BY mc.id, u.username, u.avatar_url
                """ + (viewerUserId != null ? ", cl_viewer.is_like" : "") + """
                 ORDER BY mc.created_at DESC
                LIMIT ? OFFSET ?
                """;
        if (viewerUserId != null) {
            return jdbc.query(sql, commentMapper(viewerUserId), viewerUserId, mediaId, limit, offset);
        } else {
            return jdbc.query(sql, commentMapper(viewerUserId), mediaId, limit, offset);
        }
    }

    @Override
    public int countByMediaId(int mediaId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM media_comments WHERE media_id = ? AND parent_id IS NULL AND is_deleted = false",
                Integer.class, mediaId);
        return count != null ? count : 0;
    }

    @Override
    public List<CommentData> findReplies(Long parentId, Long viewerUserId) {
        String sql = commentSql(viewerUserId) + """
                WHERE mc.parent_id = ?
                GROUP BY mc.id, u.username, u.avatar_url
                """ + (viewerUserId != null ? ", cl_viewer.is_like" : "") + """
                 ORDER BY mc.created_at ASC
                """;
        if (viewerUserId != null) {
            return jdbc.query(sql, commentMapper(viewerUserId), viewerUserId, parentId);
        } else {
            return jdbc.query(sql, commentMapper(viewerUserId), parentId);
        }
    }

    @Override
    public Optional<CommentData> findById(Long id, Long viewerUserId) {
        try {
            String sql = commentSql(viewerUserId) + """
                    WHERE mc.id = ?
                    GROUP BY mc.id, u.username, u.avatar_url
                    """ + (viewerUserId != null ? ", cl_viewer.is_like" : "");
            if (viewerUserId != null) {
                return Optional.ofNullable(
                        jdbc.queryForObject(sql, commentMapper(viewerUserId), viewerUserId, id)
                );
            } else {
                return Optional.ofNullable(
                        jdbc.queryForObject(sql, commentMapper(viewerUserId), id)
                );
            }
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Long createComment(int mediaId, Long userId, Long parentId,
                              String body, boolean isSpoiler) {
        return jdbc.queryForObject("""
                INSERT INTO media_comments (media_id, user_id, parent_id, body, is_spoiler)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, mediaId, userId, parentId, body, isSpoiler);
    }

    @Override
    public void updateComment(Long id, String body, boolean isSpoiler) {
        jdbc.update("""
                UPDATE media_comments SET
                    body       = ?,
                    is_spoiler = ?,
                    is_edited  = true,
                    updated_at = NOW()
                WHERE id = ?
                """, body, isSpoiler, id);
    }

    @Override
    public void softDeleteComment(Long id) {
        jdbc.update("""
            UPDATE media_comments SET
                is_deleted = true,
                body       = NULL,
                updated_at = NOW()
            WHERE id = ?
            """, id);
    }

    // -------------------------------------------------------------------------
    // Beğeniler
    // -------------------------------------------------------------------------

    @Override
    public void upsertLike(Long commentId, Long userId, boolean isLike) {
        jdbc.update("""
                INSERT INTO comment_likes (comment_id, user_id, is_like)
                VALUES (?, ?, ?)
                ON CONFLICT (comment_id, user_id) DO UPDATE SET is_like = EXCLUDED.is_like
                """, commentId, userId, isLike);
    }

    @Override
    public void deleteLike(Long commentId, Long userId) {
        jdbc.update(
                "DELETE FROM comment_likes WHERE comment_id = ? AND user_id = ?",
                commentId, userId);
    }

    // -------------------------------------------------------------------------
    // Puanlar
    // -------------------------------------------------------------------------

    private final RowMapper<MediaRating> ratingMapper = (rs, rn) -> new MediaRating(
            rs.getLong("id"),
            rs.getInt("media_id"),
            rs.getLong("user_id"),
            rs.getBigDecimal("overall"),
            rs.getBigDecimal("story"),
            rs.getBigDecimal("animation"),
            rs.getBigDecimal("music"),
            rs.getBigDecimal("characters"),
            rs.getBigDecimal("enjoyment"),
            rs.getObject("created_at", java.time.OffsetDateTime.class),
            rs.getObject("updated_at", java.time.OffsetDateTime.class)
    );

    @Override
    public Optional<MediaRating> findRatingByUserAndMedia(Long userId, int mediaId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM media_ratings WHERE user_id = ? AND media_id = ?",
                    ratingMapper, userId, mediaId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public void upsertRating(Long userId, int mediaId,
                             BigDecimal overall, BigDecimal story, BigDecimal animation,
                             BigDecimal music, BigDecimal characters, BigDecimal enjoyment) {
        jdbc.update("""
                INSERT INTO media_ratings
                    (user_id, media_id, overall, story, animation, music, characters, enjoyment)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (media_id, user_id) DO UPDATE SET
                    overall    = EXCLUDED.overall,
                    story      = EXCLUDED.story,
                    animation  = EXCLUDED.animation,
                    music      = EXCLUDED.music,
                    characters = EXCLUDED.characters,
                    enjoyment  = EXCLUDED.enjoyment,
                    updated_at = NOW()
                """, userId, mediaId, overall, story, animation, music, characters, enjoyment);
    }

    @Override
    public void deleteRating(Long userId, int mediaId) {
        jdbc.update(
                "DELETE FROM media_ratings WHERE user_id = ? AND media_id = ?",
                userId, mediaId);
    }

    @Override
    public void recalculateScore(int mediaId) {
        jdbc.update("""
                INSERT INTO media_score_summary (media_id, kon_score, vote_count, updated_at)
                SELECT
                    ?,
                    ROUND(AVG(overall), 2),
                    COUNT(*),
                    NOW()
                FROM media_ratings
                WHERE media_id = ? AND overall IS NOT NULL
                ON CONFLICT (media_id) DO UPDATE SET
                    kon_score  = EXCLUDED.kon_score,
                    vote_count = EXCLUDED.vote_count,
                    updated_at = NOW()
                """, mediaId, mediaId);
    }

    @Override
    public Optional<ScoreSummaryData> findScoreSummary(int mediaId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT kon_score, vote_count FROM media_score_summary WHERE media_id = ?",
                    (rs, rn) -> new ScoreSummaryData(
                            rs.getBigDecimal("kon_score"),
                            rs.getInt("vote_count")
                    ), mediaId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}