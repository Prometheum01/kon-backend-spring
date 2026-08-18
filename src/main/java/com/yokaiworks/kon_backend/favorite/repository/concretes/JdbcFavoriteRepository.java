package com.yokaiworks.kon_backend.favorite.repository.concretes;

import com.yokaiworks.kon_backend.favorite.repository.abstracts.FavoriteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class JdbcFavoriteRepository implements FavoriteRepository {

    private final JdbcTemplate jdbc;

    @Override
    public List<Integer> findFavoriteMediaIdsByUserId(Long userId) {
        return jdbc.queryForList(
                "SELECT media_id FROM user_favorites WHERE user_id = ? ORDER BY created_at DESC",
                Integer.class,
                userId
        );
    }

    @Override
    public boolean isFavorite(Long userId, int mediaId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_favorites WHERE user_id = ? AND media_id = ?",
                Integer.class,
                userId,
                mediaId
        );
        return count != null && count > 0;
    }

    @Override
    public void addFavorite(Long userId, int mediaId) {
        jdbc.update(
                "INSERT INTO user_favorites (user_id, media_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                userId,
                mediaId
        );
    }

    @Override
    public void removeFavorite(Long userId, int mediaId) {
        jdbc.update(
                "DELETE FROM user_favorites WHERE user_id = ? AND media_id = ?",
                userId,
                mediaId
        );
    }
}
