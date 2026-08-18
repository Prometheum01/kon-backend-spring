package com.yokaiworks.kon_backend.favorite.repository.abstracts;

import java.util.List;

public interface FavoriteRepository {
    List<Integer> findFavoriteMediaIdsByUserId(Long userId);
    boolean isFavorite(Long userId, int mediaId);
    void addFavorite(Long userId, int mediaId);
    void removeFavorite(Long userId, int mediaId);
}
