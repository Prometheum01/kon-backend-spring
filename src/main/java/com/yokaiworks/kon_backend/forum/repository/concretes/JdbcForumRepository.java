package com.yokaiworks.kon_backend.forum.repository.concretes;

import com.yokaiworks.kon_backend.forum.model.entity.ForumCategory;
import com.yokaiworks.kon_backend.forum.model.entity.ForumPost;
import com.yokaiworks.kon_backend.forum.model.entity.ForumThread;
import com.yokaiworks.kon_backend.forum.repository.abstracts.ForumRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class JdbcForumRepository implements ForumRepository {

    private final JdbcTemplate jdbc;

    // Güvenli sort alanları — SQL injection koruması
    private static final Set<String> ALLOWED_SORTS = Set.of(
            "latest", "oldest", "top", "hot"
    );

    // -------------------------------------------------------------------------
    // RowMapper'lar
    // -------------------------------------------------------------------------

    private final RowMapper<ForumCategory> categoryMapper = (rs, rn) -> new ForumCategory(
            rs.getInt("id"),
            rs.getObject("parent_id", Integer.class),
            rs.getString("name"),
            rs.getString("slug"),
            rs.getString("description"),
            rs.getInt("display_order"),
            rs.getBoolean("is_active"),
            rs.getBoolean("requires_flair"),
            rs.getBoolean("mod_only_post")
    );

    private RowMapper<ThreadData> threadMapper(Long viewerUserId) {
        return (rs, rn) -> new ThreadData(
                rs.getLong("id"),
                rs.getInt("category_id"),
                rs.getString("category_name"),
                rs.getString("category_slug"),
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("avatar_url"),
                rs.getString("user_role"),
                rs.getObject("flair_id", Integer.class),
                rs.getString("flair_name"),
                rs.getString("flair_color"),
                rs.getString("title"),
                rs.getString("body"),
                rs.getString("status"),
                rs.getBoolean("is_pinned"),
                rs.getBoolean("is_spoiler"),
                rs.getInt("view_count"),
                rs.getInt("post_count"),
                rs.getInt("like_count"),
                viewerUserId != null ? rs.getObject("is_liked", Boolean.class) : null,
                rs.getObject("last_post_at", java.time.OffsetDateTime.class),
                rs.getObject("created_at", java.time.OffsetDateTime.class),
                rs.getObject("updated_at", java.time.OffsetDateTime.class)
        );
    }

    private RowMapper<PostData> postMapper(Long viewerUserId) {
        return (rs, rn) -> new PostData(
                rs.getLong("id"),
                rs.getLong("thread_id"),
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("avatar_url"),
                rs.getString("user_role"),
                rs.getObject("quote_post_id", Long.class),
                rs.getString("quote_username"),
                rs.getString("quote_body_preview"),
                rs.getBoolean("is_deleted") ? "[silindi]" : rs.getString("body"),
                rs.getBoolean("is_spoiler"),
                rs.getBoolean("is_edited"),
                rs.getBoolean("is_deleted"),
                rs.getInt("like_count"),
                viewerUserId != null ? rs.getObject("is_liked", Boolean.class) : null,
                rs.getObject("created_at", java.time.OffsetDateTime.class),
                rs.getObject("updated_at", java.time.OffsetDateTime.class)
        );
    }

    // -------------------------------------------------------------------------
    // Thread base SQL
    // -------------------------------------------------------------------------

    private String threadSql(Long viewerUserId) {
        String isLikedSelect = viewerUserId != null
                ? "EXISTS(SELECT 1 FROM forum_thread_likes WHERE thread_id = ft.id AND user_id = ?) AS is_liked"
                : "NULL::boolean AS is_liked";

        return """
                SELECT ft.*,
                       fc.name AS category_name, fc.slug AS category_slug,
                       u.username, u.avatar_url, u.role AS user_role,
                       ff.id AS flair_id, ff.name AS flair_name, ff.color AS flair_color,
                       %s
                FROM forum_threads ft
                JOIN forum_categories fc ON ft.category_id = fc.id
                JOIN users u ON ft.user_id = u.id
                LEFT JOIN forum_flairs ff ON ft.flair_id = ff.id
                """.formatted(isLikedSelect);
    }

    private String postSql(Long viewerUserId) {
        String isLikedSelect = viewerUserId != null
                ? "EXISTS(SELECT 1 FROM forum_post_likes WHERE post_id = fp.id AND user_id = ?) AS is_liked"
                : "NULL::boolean AS is_liked";

        return """
                SELECT fp.*,
                       u.username, u.avatar_url, u.role AS user_role,
                       qu.username AS quote_username,
                       LEFT(qp.body, 200) AS quote_body_preview,
                       %s
                FROM forum_posts fp
                JOIN users u ON fp.user_id = u.id
                LEFT JOIN forum_posts qp ON fp.quote_post_id = qp.id
                LEFT JOIN users qu ON qp.user_id = qu.id
                """.formatted(isLikedSelect);
    }

    // -------------------------------------------------------------------------
    // Kategoriler
    // -------------------------------------------------------------------------

    @Override
    public List<ForumCategory> findAllCategories() {
        return jdbc.query("""
                SELECT * FROM forum_categories
                WHERE is_active = true
                ORDER BY display_order ASC
                """, categoryMapper);
    }

    @Override
    public Optional<ForumCategory> findCategoryBySlug(String slug) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM forum_categories WHERE slug = ? AND is_active = true",
                    categoryMapper, slug));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public int countThreadsByCategory(int categoryId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM forum_threads WHERE category_id = ? AND status != 'DELETED'",
                Integer.class, categoryId);
        return count != null ? count : 0;
    }

    @Override
    public int countThreadsByCategory(int categoryId, String status) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM forum_threads WHERE category_id = ? AND status = ?::thread_status",
                Integer.class, categoryId, status);
        return count != null ? count : 0;
    }

    // -------------------------------------------------------------------------
    // Thread'ler
    // -------------------------------------------------------------------------

    @Override
    public List<ThreadData> findThreadsByCategory(int categoryId, String sort,
                                                  int limit, int offset, Long viewerUserId) {
        String orderBy = switch (ALLOWED_SORTS.contains(sort) ? sort : "latest") {
            case "oldest" -> "ft.created_at ASC";
            case "top"    -> "ft.like_count DESC, ft.created_at DESC";
            case "hot"    -> "ft.post_count DESC, ft.last_post_at DESC";
            default       -> "ft.is_pinned DESC, ft.last_post_at DESC";
        };

        String sql = threadSql(viewerUserId) + """
                WHERE ft.category_id = ? AND ft.status != 'DELETED'
                ORDER BY\s""" + orderBy + """
                 LIMIT ? OFFSET ?
                """;

        if (viewerUserId != null) {
            return jdbc.query(sql, threadMapper(viewerUserId), viewerUserId, categoryId, limit, offset);
        } else {
            return jdbc.query(sql, threadMapper(viewerUserId), categoryId, limit, offset);
        }
    }

    @Override
    public List<ThreadData> findThreadsByMedia(int mediaId, int limit, int offset, Long viewerUserId) {
        String sql = threadSql(viewerUserId) + """
                JOIN forum_thread_tags ftt ON ft.id = ftt.thread_id
                WHERE ftt.media_id = ? AND ft.status != 'DELETED'
                ORDER BY ft.is_pinned DESC, ft.last_post_at DESC
                LIMIT ? OFFSET ?
                """;
        if (viewerUserId != null) {
            return jdbc.query(sql, threadMapper(viewerUserId), viewerUserId, mediaId, limit, offset);
        } else {
            return jdbc.query(sql, threadMapper(viewerUserId), mediaId, limit, offset);
        }
    }

    @Override
    public int countThreadsByMedia(int mediaId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM forum_threads ft
                JOIN forum_thread_tags ftt ON ft.id = ftt.thread_id
                WHERE ftt.media_id = ? AND ft.status != 'DELETED'
                """, Integer.class, mediaId);
        return count != null ? count : 0;
    }

    @Override
    public Optional<ThreadData> findThreadById(Long threadId, Long viewerUserId) {
        try {
            String sql = threadSql(viewerUserId) + "WHERE ft.id = ? AND ft.status != 'DELETED'";
            if (viewerUserId != null) {
                return Optional.ofNullable(
                        jdbc.queryForObject(sql, threadMapper(viewerUserId), viewerUserId, threadId)
                );
            } else {
                return Optional.ofNullable(
                        jdbc.queryForObject(sql, threadMapper(viewerUserId), threadId)
                );
            }
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Long createThread(int categoryId, Long userId, Integer flairId,
                             String title, String body, boolean isSpoiler) {
        return jdbc.queryForObject("""
                INSERT INTO forum_threads (category_id, user_id, flair_id, title, body, is_spoiler)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, categoryId, userId, flairId, title, body, isSpoiler);
    }

    @Override
    public void updateThread(Long threadId, Integer flairId, String title,
                             String body, boolean isSpoiler) {
        jdbc.update("""
                UPDATE forum_threads SET
                    flair_id   = COALESCE(?, flair_id),
                    title      = ?,
                    body       = ?,
                    is_spoiler = ?,
                    updated_at = NOW()
                WHERE id = ?
                """, flairId, title, body, isSpoiler, threadId);
    }

    @Override
    public void updateThreadStatus(Long threadId, String status) {
        jdbc.update("""
                UPDATE forum_threads SET status = ?::thread_status, updated_at = NOW()
                WHERE id = ?
                """, status, threadId);
    }

    @Override
    public void updateThreadPin(Long threadId, boolean isPinned) {
        jdbc.update("UPDATE forum_threads SET is_pinned = ? WHERE id = ?", isPinned, threadId);
    }

    @Override
    public void softDeleteThread(Long threadId) {
        jdbc.update("""
                UPDATE forum_threads SET status = 'DELETED', updated_at = NOW()
                WHERE id = ?
                """, threadId);
    }

    @Override
    public void incrementViewCount(Long threadId) {
        jdbc.update("UPDATE forum_threads SET view_count = view_count + 1 WHERE id = ?", threadId);
    }

    @Override
    public void likeThread(Long threadId, Long userId) {
        jdbc.update("""
                INSERT INTO forum_thread_likes (thread_id, user_id)
                VALUES (?, ?) ON CONFLICT DO NOTHING
                """, threadId, userId);
        jdbc.update("UPDATE forum_threads SET like_count = like_count + 1 WHERE id = ?", threadId);
    }

    @Override
    public void unlikeThread(Long threadId, Long userId) {
        int deleted = jdbc.update(
                "DELETE FROM forum_thread_likes WHERE thread_id = ? AND user_id = ?",
                threadId, userId);
        if (deleted > 0) {
            jdbc.update("UPDATE forum_threads SET like_count = GREATEST(like_count - 1, 0) WHERE id = ?", threadId);
        }
    }

    @Override
    public void addThreadTag(Long threadId, int mediaId, Integer episode) {
        jdbc.update("""
                INSERT INTO forum_thread_tags (thread_id, media_id, episode)
                VALUES (?, ?, ?) ON CONFLICT DO NOTHING
                """, threadId, mediaId, episode);
    }

    @Override
    public void removeThreadTags(Long threadId) {
        jdbc.update("DELETE FROM forum_thread_tags WHERE thread_id = ?", threadId);
    }

    @Override
    public List<ThreadTagData> findTagsByThreadId(Long threadId) {
        return jdbc.query("""
                SELECT ftt.media_id, m.title_romaji, m.title_english,
                       m.cover_image_medium, ftt.episode
                FROM forum_thread_tags ftt
                JOIN media m ON ftt.media_id = m.id
                WHERE ftt.thread_id = ?
                ORDER BY m.title_romaji
                """,
                (rs, rn) -> new ThreadTagData(
                        rs.getInt("media_id"),
                        rs.getString("title_romaji"),
                        rs.getString("title_english"),
                        rs.getString("cover_image_medium"),
                        rs.getObject("episode", Integer.class)
                ), threadId);
    }

    // -------------------------------------------------------------------------
    // Postlar
    // -------------------------------------------------------------------------

    @Override
    public List<PostData> findPostsByThread(Long threadId, int limit, int offset, Long viewerUserId) {
        String sql = postSql(viewerUserId) + """
                WHERE fp.thread_id = ?
                ORDER BY fp.created_at ASC
                LIMIT ? OFFSET ?
                """;
        if (viewerUserId != null) {
            return jdbc.query(sql, postMapper(viewerUserId), viewerUserId, threadId, limit, offset);
        } else {
            return jdbc.query(sql, postMapper(viewerUserId), threadId, limit, offset);
        }
    }

    @Override
    public int countPostsByThread(Long threadId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM forum_posts WHERE thread_id = ? AND is_deleted = false",
                Integer.class, threadId);
        return count != null ? count : 0;
    }

    @Override
    public Optional<PostData> findPostById(Long postId, Long viewerUserId) {
        try {
            String sql = postSql(viewerUserId) + "WHERE fp.id = ?";
            if (viewerUserId != null) {
                return Optional.ofNullable(
                        jdbc.queryForObject(sql, postMapper(viewerUserId), viewerUserId, postId)
                );
            } else {
                return Optional.ofNullable(
                        jdbc.queryForObject(sql, postMapper(viewerUserId), postId)
                );
            }
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Long createPost(Long threadId, Long userId, Long quotePostId,
                           String body, boolean isSpoiler) {
        Long postId = jdbc.queryForObject("""
                INSERT INTO forum_posts (thread_id, user_id, quote_post_id, body, is_spoiler)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, threadId, userId, quotePostId, body, isSpoiler);

        // Thread cache güncelle
        jdbc.update("""
                UPDATE forum_threads SET
                    post_count  = post_count + 1,
                    last_post_at = NOW()
                WHERE id = ?
                """, threadId);

        return postId;
    }

    @Override
    public void updatePost(Long postId, String body, boolean isSpoiler) {
        jdbc.update("""
                UPDATE forum_posts SET
                    body       = ?,
                    is_spoiler = ?,
                    is_edited  = true,
                    updated_at = NOW()
                WHERE id = ?
                """, body, isSpoiler, postId);
    }

    @Override
    public void softDeletePost(Long postId) {
        int updated = jdbc.update("""
                UPDATE forum_posts SET
                    is_deleted = true,
                    body       = NULL,
                    updated_at = NOW()
                WHERE id = ?
                """, postId);

        if (updated > 0) {
            jdbc.update("""
                    UPDATE forum_threads SET
                        post_count = GREATEST(post_count - 1, 0)
                    WHERE id = (SELECT thread_id FROM forum_posts WHERE id = ?)
                    """, postId);
        }
    }

    @Override
    public void likePost(Long postId, Long userId) {
        jdbc.update("""
                INSERT INTO forum_post_likes (post_id, user_id)
                VALUES (?, ?) ON CONFLICT DO NOTHING
                """, postId, userId);
        jdbc.update("UPDATE forum_posts SET like_count = like_count + 1 WHERE id = ?", postId);
    }

    @Override
    public void unlikePost(Long postId, Long userId) {
        int deleted = jdbc.update(
                "DELETE FROM forum_post_likes WHERE post_id = ? AND user_id = ?",
                postId, userId);
        if (deleted > 0) {
            jdbc.update("UPDATE forum_posts SET like_count = GREATEST(like_count - 1, 0) WHERE id = ?", postId);
        }
    }

    @Override
    public List<FlairData> findAllFlairs() {
        return jdbc.query("""
                SELECT id, name, color FROM forum_flairs
                WHERE is_active = true ORDER BY id
                """,
                (rs, rn) -> new FlairData(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("color")
                ));
    }
}