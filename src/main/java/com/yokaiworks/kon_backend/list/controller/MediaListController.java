package com.yokaiworks.kon_backend.list.controller;

import com.yokaiworks.kon_backend.list.model.dto.*;
import com.yokaiworks.kon_backend.list.service.abstracts.MediaListService;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Liste endpoint'leri.
 *
 * Standart liste:
 *   GET  /api/users/{username}/list              → başkasının listesi
 *   GET  /api/me/list                            → kendi listesi (private dahil)
 *   PUT  /api/me/list/{mediaId}                  → ekle/güncelle
 *   DELETE /api/me/list/{mediaId}                → sil
 *
 * Custom listeler:
 *   GET  /api/users/{username}/lists             → başkasının listeleri (public)
 *   GET  /api/users/{username}/lists/{slug}      → liste detayı
 *   GET  /api/me/lists                           → kendi listeleri (private dahil)
 *   POST /api/me/lists                           → oluştur
 *   PUT  /api/me/lists/{listId}                  → güncelle
 *   DELETE /api/me/lists/{listId}                → sil
 *   POST /api/me/lists/{listId}/entries/{mediaId} → listeye ekle
 *   DELETE /api/me/lists/{listId}/entries/{mediaId} → listeden çıkar
 *
 * Reaksiyonlar:
 *   POST   /api/lists/{listId}/reactions         → reaksiyon ekle
 *   DELETE /api/lists/{listId}/reactions         → reaksiyon kaldır
 */
@RestController
@RequiredArgsConstructor
public class MediaListController {

    private final MediaListService mediaListService;

    // -------------------------------------------------------------------------
    // Başkasının listesi — public
    // -------------------------------------------------------------------------

    @GetMapping("/api/users/{username}/list")
    public ResponseEntity<PageResultDto<MediaEntryDto>> getUserList(
            @PathVariable String username,
            @AuthenticationPrincipal Long viewerUserId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "20") int perPage
    ) {
        return ResponseEntity.ok(
                mediaListService.getListByUsername(username, viewerUserId, status, type, page, perPage)
        );
    }

    @GetMapping("/api/users/{username}/lists")
    public ResponseEntity<List<CustomListDto>> getUserCustomLists(
            @PathVariable String username,
            @AuthenticationPrincipal Long viewerUserId
    ) {
        return ResponseEntity.ok(
                mediaListService.getCustomListsByUsername(username, viewerUserId)
        );
    }

    @GetMapping("/api/users/{username}/lists/{slug}")
    public ResponseEntity<CustomListDto> getCustomListBySlug(
            @PathVariable String username,
            @PathVariable String slug,
            @AuthenticationPrincipal Long viewerUserId
    ) {
        return ResponseEntity.ok(
                mediaListService.getCustomListBySlug(username, slug, viewerUserId)
        );
    }

    // -------------------------------------------------------------------------
    // Kendi listesi — giriş gerekli
    // -------------------------------------------------------------------------

    @GetMapping("/api/me/list")
    public ResponseEntity<PageResultDto<MediaEntryDto>> getMyList(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "20") int perPage
    ) {
        return ResponseEntity.ok(
                mediaListService.getMyList(userId, status, type, page, perPage)
        );
    }

    @PutMapping("/api/me/list/{mediaId}")
    public ResponseEntity<MediaEntryDto> upsertEntry(
            @AuthenticationPrincipal Long userId,
            @PathVariable int mediaId,
            @Valid @RequestBody UpsertEntryDto dto
    ) {
        return ResponseEntity.ok(mediaListService.upsertEntry(userId, mediaId, dto));
    }

    @DeleteMapping("/api/me/list/{mediaId}")
    public ResponseEntity<Void> deleteEntry(
            @AuthenticationPrincipal Long userId,
            @PathVariable int mediaId
    ) {
        mediaListService.deleteEntry(userId, mediaId);
        return ResponseEntity.noContent().build();
    }

    // -------------------------------------------------------------------------
    // Kendi custom listeleri — giriş gerekli
    // -------------------------------------------------------------------------

    @GetMapping("/api/me/lists")
    public ResponseEntity<List<CustomListDto>> getMyCustomLists(
            @AuthenticationPrincipal Long userId
    ) {
        return ResponseEntity.ok(mediaListService.getMyCustomLists(userId));
    }

    @PostMapping("/api/me/lists")
    public ResponseEntity<CustomListDto> createCustomList(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody CreateCustomListDto dto
    ) {
        return ResponseEntity.ok(mediaListService.createCustomList(userId, dto));
    }

    @PutMapping("/api/me/lists/{listId}")
    public ResponseEntity<CustomListDto> updateCustomList(
            @PathVariable Long listId,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody CreateCustomListDto dto
    ) {
        return ResponseEntity.ok(mediaListService.updateCustomList(listId, userId, dto));
    }

    @DeleteMapping("/api/me/lists/{listId}")
    public ResponseEntity<Void> deleteCustomList(
            @PathVariable Long listId,
            @AuthenticationPrincipal Long userId
    ) {
        mediaListService.deleteCustomList(listId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/me/lists/{listId}/entries/{mediaId}")
    public ResponseEntity<Void> addToCustomList(
            @PathVariable Long listId,
            @PathVariable int mediaId,
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) String note
    ) {
        mediaListService.addToCustomList(listId, userId, mediaId, note);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/api/me/lists/{listId}/entries/{mediaId}")
    public ResponseEntity<Void> removeFromCustomList(
            @PathVariable Long listId,
            @PathVariable int mediaId,
            @AuthenticationPrincipal Long userId
    ) {
        mediaListService.removeFromCustomList(listId, userId, mediaId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/lists/{listId}/entries")
    public ResponseEntity<PageResultDto<CustomListEntryDto>> getCustomListEntries(
            @PathVariable Long listId,
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "50") int perPage
    ) {
        return ResponseEntity.ok(mediaListService.getCustomListEntries(listId, page, perPage));
    }

    // -------------------------------------------------------------------------
    // Reaksiyonlar — giriş gerekli
    // -------------------------------------------------------------------------

    @PostMapping("/api/lists/{listId}/reactions")
    public ResponseEntity<Void> upsertReaction(
            @PathVariable Long listId,
            @AuthenticationPrincipal Long userId,
            @RequestBody Map<String, String> body
    ) {
        String emoji = body.get("emoji");
        if (emoji == null || emoji.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        mediaListService.upsertReaction(listId, userId, emoji);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/api/lists/{listId}/reactions")
    public ResponseEntity<Void> deleteReaction(
            @PathVariable Long listId,
            @AuthenticationPrincipal Long userId
    ) {
        mediaListService.deleteReaction(listId, userId);
        return ResponseEntity.noContent().build();
    }
}