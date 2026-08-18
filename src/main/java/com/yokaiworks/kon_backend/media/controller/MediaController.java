package com.yokaiworks.kon_backend.media.controller;

import com.yokaiworks.kon_backend.media.model.dto.*;
import com.yokaiworks.kon_backend.media.service.abstracts.MediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Media endpoint'leri — herkese açık (auth gerekmez).
 *
 * GET /api/media                    → liste (filtreli, sayfalı)
 * GET /api/media/{id}               → detay
 * GET /api/media/{id}/characters    → karakter listesi (sayfalı)
 * GET /api/media/{id}/staff         → yapım ekibi (sayfalı)
 * GET /api/media/{id}/relations     → ilişkili media
 *
 * Alias endpoint'ler:
 * GET /api/anime   → /api/media?type=ANIME
 * GET /api/manga   → /api/media?type=MANGA
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MediaController {
    private final MediaService mediaService;

    // -------------------------------------------------------------------------
    // Liste endpoint'leri
    // -------------------------------------------------------------------------

    @GetMapping("/media")
    public ResponseEntity<PageResultDto<MediaCardDto>> getMediaList(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String format,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String season,
            @RequestParam(required = false) Integer seasonYear,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "POPULARITY") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int perPage
    ) {
        MediaFilterDto filter = new MediaFilterDto(
                type, format, status, season, seasonYear,
                genre, search, sort, page, perPage
        );
        return ResponseEntity.ok(mediaService.getMediaList(filter));
    }

    /**
     * Alias: /api/anime → /api/media?type=ANIME
     */
    @GetMapping("/anime")
    public ResponseEntity<PageResultDto<MediaCardDto>> getAnimeList(
            @RequestParam(required = false) String format,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String season,
            @RequestParam(required = false) Integer seasonYear,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "POPULARITY") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int perPage
    ) {
        MediaFilterDto filter = new MediaFilterDto(
                "ANIME", format, status, season, seasonYear,
                genre, search, sort, page, perPage
        );
        return ResponseEntity.ok(mediaService.getMediaList(filter));
    }

    /**
     * Alias: /api/manga → /api/media?type=MANGA
     */
    @GetMapping("/manga")
    public ResponseEntity<PageResultDto<MediaCardDto>> getMangaList(
            @RequestParam(required = false) String format,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String season,
            @RequestParam(required = false) Integer seasonYear,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "POPULARITY") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int perPage
    ) {
        MediaFilterDto filter = new MediaFilterDto(
                "MANGA", format, status, season, seasonYear,
                genre, search, sort, page, perPage
        );
        return ResponseEntity.ok(mediaService.getMediaList(filter));
    }

    // -------------------------------------------------------------------------
    // Detay endpoint'leri
    // -------------------------------------------------------------------------

    @GetMapping("/media/{id}")
    public ResponseEntity<MediaDetailDto> getMediaDetail(@PathVariable int id) {
        return ResponseEntity.ok(mediaService.getMediaDetail(id));
    }

    @GetMapping("/anime/{id}")
    public ResponseEntity<MediaDetailDto> getAnimeDetail(@PathVariable int id) {
        return ResponseEntity.ok(mediaService.getMediaDetail(id));
    }

    @GetMapping("/manga/{id}")
    public ResponseEntity<MediaDetailDto> getMangaDetail(@PathVariable int id) {
        return ResponseEntity.ok(mediaService.getMediaDetail(id));
    }

    // -------------------------------------------------------------------------
    // Alt kaynak endpoint'leri
    // -------------------------------------------------------------------------

    @GetMapping("/media/{id}/characters")
    public ResponseEntity<PageResultDto<CharacterCardDto>> getCharacters(
            @PathVariable int id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "25") int perPage
    ) {
        return ResponseEntity.ok(mediaService.getCharacters(id, page, perPage));
    }

    @GetMapping("/media/{id}/staff")
    public ResponseEntity<PageResultDto<StaffCardDto>> getStaff(
            @PathVariable int id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "25") int perPage
    ) {
        return ResponseEntity.ok(mediaService.getStaff(id, page, perPage));
    }

    @GetMapping("/media/{id}/relations")
    public ResponseEntity<List<RelationDto>> getRelations(@PathVariable int id) {
        return ResponseEntity.ok(mediaService.getRelations(id));
    }

    /**
     * Veritabanındaki tüm türlerin (genres) listesini döner.
     */
    @GetMapping("/genres")
    public ResponseEntity<List<String>> getAllGenres() {
        return ResponseEntity.ok(mediaService.getAllGenres());
    }
}