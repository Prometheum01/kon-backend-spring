package com.yokaiworks.kon_backend.profile.repository.concretes;

import com.yokaiworks.kon_backend.profile.model.entity.UserProfile;
import com.yokaiworks.kon_backend.profile.model.entity.UserStats;
import com.yokaiworks.kon_backend.profile.repository.abstracts.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcProfileRepository implements ProfileRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<UserProfile> profileMapper = (rs, rn) -> new UserProfile(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("email"),
            rs.getString("role"),
            rs.getBoolean("is_email_verified"),
            rs.getBoolean("is_active"),
            rs.getString("avatar_url"),
            rs.getString("banner_url"),
            rs.getString("bio"),
            rs.getString("pronouns"),
            rs.getString("location"),
            rs.getString("website_url"),
            rs.getObject("created_at", java.time.OffsetDateTime.class),
            rs.getObject("updated_at", java.time.OffsetDateTime.class)
    );

    private final RowMapper<UserStats> statsMapper = (rs, rn) -> new UserStats(
            rs.getLong("user_id"),
            rs.getInt("anime_count"),
            rs.getInt("manga_count"),
            rs.getInt("episodes_watched"),
            rs.getInt("chapters_read"),
            rs.getBigDecimal("mean_score"),
            rs.getObject("updated_at", java.time.OffsetDateTime.class)
    );

    @Override
    public Optional<UserProfile> findByUsername(String username) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM users WHERE LOWER(username) = LOWER(?)",
                    profileMapper, username
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<UserProfile> findById(Long userId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM users WHERE id = ?",
                    profileMapper, userId
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public void updateProfile(Long userId, String bio, String pronouns,
                              String location, String websiteUrl,
                              String avatarUrl, String bannerUrl) {
        jdbc.update("""
                UPDATE users SET
                    bio         = COALESCE(?, bio),
                    pronouns    = COALESCE(?, pronouns),
                    location    = COALESCE(?, location),
                    website_url = COALESCE(?, website_url),
                    avatar_url  = COALESCE(?, avatar_url),
                    banner_url  = COALESCE(?, banner_url),
                    updated_at  = NOW()
                WHERE id = ?
                """,
                bio, pronouns, location, websiteUrl, avatarUrl, bannerUrl, userId
        );
    }

    @Override
    public Optional<UserStats> findStatsByUserId(Long userId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM user_stats WHERE user_id = ?",
                    statsMapper, userId
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    /**
     * Kullanıcının istatistiklerini liste tablosundan hesaplayıp günceller.
     * Entry eklenince/güncellenince/silinince çağrılır.
     */
    @Override
    public void recalculateStats(Long userId) {
        jdbc.update("""
                INSERT INTO user_stats (user_id, anime_count, manga_count,
                    episodes_watched, chapters_read, mean_score, updated_at)
                SELECT
                    ?,
                    COUNT(*) FILTER (WHERE m.type = 'ANIME'),
                    COUNT(*) FILTER (WHERE m.type = 'MANGA'),
                    COALESCE(SUM(ume.progress) FILTER (WHERE m.type = 'ANIME'), 0),
                    COALESCE(SUM(ume.progress) FILTER (WHERE m.type = 'MANGA'), 0),
                    ROUND(AVG(ume.score) FILTER (WHERE ume.score IS NOT NULL), 2),
                    NOW()
                FROM user_media_entries ume
                JOIN media m ON ume.media_id = m.id
                WHERE ume.user_id = ?
                  AND ume.status = 'COMPLETED'
                ON CONFLICT (user_id) DO UPDATE SET
                    anime_count      = EXCLUDED.anime_count,
                    manga_count      = EXCLUDED.manga_count,
                    episodes_watched = EXCLUDED.episodes_watched,
                    chapters_read    = EXCLUDED.chapters_read,
                    mean_score       = EXCLUDED.mean_score,
                    updated_at       = NOW()
                """, userId, userId
        );
    }

    @Override
    public void follow(Long followerId, Long followingId) {
        jdbc.update("""
                INSERT INTO user_follows (follower_id, following_id)
                VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, followerId, followingId
        );
    }

    @Override
    public void unfollow(Long followerId, Long followingId) {
        jdbc.update(
                "DELETE FROM user_follows WHERE follower_id = ? AND following_id = ?",
                followerId, followingId
        );
    }

    @Override
    public boolean isFollowing(Long followerId, Long followingId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_follows WHERE follower_id = ? AND following_id = ?",
                Integer.class, followerId, followingId
        );
        return count != null && count > 0;
    }

    @Override
    public int getFollowerCount(Long userId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_follows WHERE following_id = ?",
                Integer.class, userId
        );
        return count != null ? count : 0;
    }

    @Override
    public int getFollowingCount(Long userId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_follows WHERE follower_id = ?",
                Integer.class, userId
        );
        return count != null ? count : 0;
    }
}