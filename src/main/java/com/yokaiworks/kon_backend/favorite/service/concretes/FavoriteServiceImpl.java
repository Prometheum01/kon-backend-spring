package com.yokaiworks.kon_backend.favorite.service.concretes;

import com.yokaiworks.kon_backend.favorite.repository.abstracts.FavoriteRepository;
import com.yokaiworks.kon_backend.favorite.service.abstracts.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl implements FavoriteService {

    private final FavoriteRepository favoriteRepository;

    @Override
    public List<Integer> getFavoriteMediaIds(Long userId) {
        return favoriteRepository.findFavoriteMediaIdsByUserId(userId);
    }

    @Override
    public boolean isFavorite(Long userId, int mediaId) {
        return favoriteRepository.isFavorite(userId, mediaId);
    }

    @Override
    public void addFavorite(Long userId, int mediaId) {
        favoriteRepository.addFavorite(userId, mediaId);
    }

    @Override
    public void removeFavorite(Long userId, int mediaId) {
        favoriteRepository.removeFavorite(userId, mediaId);
    }
}
