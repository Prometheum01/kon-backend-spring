package com.yokaiworks.kon_backend.sync.controller;

import com.yokaiworks.kon_backend.sync.service.CharacterSyncService;
import com.yokaiworks.kon_backend.sync.service.FullSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Sync yönetimi — admin endpoint'leri.
 *
 * POST /api/admin/sync/full
 * ?limit=100 → ilk 100 anime+manga+karakterler (test)
 * ?limit=0 → tümü (varsayılan)
 * ?types=ANIME → sadece anime (ANIME | MANGA | BOTH)
 *
 * POST /api/admin/sync/media → sadece media bilgileri
 * POST /api/admin/sync/characters → sadece karakter+staff
 * GET /api/admin/sync/status → durum
 * DELETE /api/admin/sync/progress?type=ANIME → o tipin ilerleme kaydını
 * sıfırlar (YENİ)
 *
 * Sıfırdan doldurmak için:
 * 1. TRUNCATE media CASCADE;
 * 2. DELETE /api/admin/sync/progress?type=ANIME
 * DELETE /api/admin/sync/progress?type=MANGA
 * (BUNU ATLAMAYIN — media_sync_progress tablosu TRUNCATE'ten etkilenmez,
 * sıfırlamazsanız sistem "zaten senkron" sanıp sayfaları atlar.)
 * 3. POST /api/admin/sync/full
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/sync")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class SyncController {

    private final FullSyncService fullSyncService;
    private final CharacterSyncService characterSyncService;
    private final JdbcTemplate jdbc;

    @PostMapping("/full")
    public ResponseEntity<Map<String, Object>> startFullSync(
            @RequestParam(defaultValue = "0") int limit,
            @RequestParam(defaultValue = "BOTH") String types) {
        if (fullSyncService.isRunning() || characterSyncService.isRunning()) {
            return ResponseEntity.ok(Map.of(
                    "status", "already_running",
                    "message", "Sync zaten çalışıyor.",
                    "currentStatus", fullSyncService.getStatus()));
        }

        fullSyncService.startFullSync(limit, types.toUpperCase());

        return ResponseEntity.ok(Map.of(
                "status", "started",
                "message", String.format("Tam sync başlatıldı (limit=%d, types=%s).", limit, types),
                "note", "Log ve /status ile takip edin."));
    }

    @PostMapping("/media")
    public ResponseEntity<Map<String, Object>> startMediaSync(
            @RequestParam(defaultValue = "0") int limit,
            @RequestParam(defaultValue = "BOTH") String types) {
        if (fullSyncService.isRunning()) {
            return ResponseEntity.ok(Map.of("status", "already_running"));
        }

        fullSyncService.startMediaSync(limit, types.toUpperCase());

        return ResponseEntity.ok(Map.of(
                "status", "started",
                "message", String.format("Media sync başlatıldı (limit=%d, types=%s).", limit, types)));
    }

    @PostMapping("/characters")
    public ResponseEntity<Map<String, Object>> startCharacterSync() {
        if (characterSyncService.isRunning()) {
            return ResponseEntity.ok(Map.of("status", "already_running"));
        }

        // media_sync_status boşsa otomatik doldur
        int inserted = fillSyncStatus();
        if (inserted > 0) {
            log.info("{} media için sync_status kaydı oluşturuldu.", inserted);
        }

        characterSyncService.startSync();

        return ResponseEntity.ok(Map.of(
                "status", "started",
                "message", "Karakter+staff sync başlatıldı."));
    }

    @GetMapping("/status")
    public ResponseEntity<FullSyncService.SyncStatus> getStatus() {
        return ResponseEntity.ok(fullSyncService.getStatus());
    }

    /**
     * YENİ — Bir tipin (ANIME/MANGA) sayfalama ilerleme kaydını sıfırlar.
     * TRUNCATE sonrası sıfırdan sync yapmadan önce mutlaka çağrılmalı.
     */
    @DeleteMapping("/progress")
    public ResponseEntity<Map<String, Object>> resetProgress(
            @RequestParam String type) {
        String normalized = type.toUpperCase();
        fullSyncService.resetProgress(normalized);

        return ResponseEntity.ok(Map.of(
                "status", "reset",
                "type", normalized));
    }

    // media_sync_status boşsa otomatik doldur
    private int fillSyncStatus() {
        return jdbc.update("""
                INSERT INTO media_sync_status (media_id)
                SELECT id FROM media
                ON CONFLICT (media_id) DO NOTHING
                """);
    }
}