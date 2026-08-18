package com.yokaiworks.kon_backend.favorite.service.abstracts;

import java.util.List;

public interface FavoriteService {
    List<Integer> getFavoriteMediaIds(Long userId);
    boolean isFavorite(Long userId, int mediaId);
    void addFavorite(Long userId, int mediaId);
    void removeFavorite(Long userId, int mediaId);
}
