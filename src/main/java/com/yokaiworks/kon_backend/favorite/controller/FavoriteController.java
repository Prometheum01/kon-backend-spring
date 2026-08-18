package com.yokaiworks.kon_backend.favorite.controller;

import com.yokaiworks.kon_backend.favorite.service.abstracts.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/me/favorites")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    @GetMapping
    public ResponseEntity<List<Integer>> getFavoriteMediaIds(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(favoriteService.getFavoriteMediaIds(userId));
    }

    @GetMapping("/{mediaId}")
    public ResponseEntity<Map<String, Boolean>> isFavorite(
            @AuthenticationPrincipal Long userId,
            @PathVariable int mediaId
    ) {
        boolean fav = favoriteService.isFavorite(userId, mediaId);
        return ResponseEntity.ok(Map.of("isFavorite", fav));
    }

    @PostMapping("/{mediaId}")
    public ResponseEntity<Void> addFavorite(
            @AuthenticationPrincipal Long userId,
            @PathVariable int mediaId
    ) {
        favoriteService.addFavorite(userId, mediaId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{mediaId}")
    public ResponseEntity<Void> removeFavorite(
            @AuthenticationPrincipal Long userId,
            @PathVariable int mediaId
    ) {
        favoriteService.removeFavorite(userId, mediaId);
        return ResponseEntity.noContent().build();
    }
}
