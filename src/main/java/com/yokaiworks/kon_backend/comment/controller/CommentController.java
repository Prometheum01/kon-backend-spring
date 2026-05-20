package com.yokaiworks.kon_backend.comment.controller;

import com.yokaiworks.kon_backend.comment.model.dto.CommentDto;
import com.yokaiworks.kon_backend.comment.model.dto.CreateCommentDto;
import com.yokaiworks.kon_backend.comment.model.dto.RatingDtos.*;
import com.yokaiworks.kon_backend.comment.service.abstracts.CommentService;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * Yorum ve puanlama endpoint'leri.
 *
 * Yorumlar:
 *   GET    /api/media/{mediaId}/comments         → yorum listesi
 *   POST   /api/media/{mediaId}/comments         → yorum yaz
 *   PUT    /api/media/{mediaId}/comments/{id}    → yorum güncelle
 *   DELETE /api/media/{mediaId}/comments/{id}    → yorum sil
 *   POST   /api/media/{mediaId}/comments/{id}/like    → beğen
 *   DELETE /api/media/{mediaId}/comments/{id}/like    → beğeniyi kaldır
 *
 * Puanlar:
 *   GET    /api/media/{mediaId}/rating           → kendi puanım
 *   PUT    /api/media/{mediaId}/rating           → puan ver/güncelle
 *   DELETE /api/media/{mediaId}/rating           → puanı kaldır
 *   GET    /api/media/{mediaId}/score            → puan özeti (herkes)
 */
@RestController
@RequestMapping("/api/media/{mediaId}")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    // -------------------------------------------------------------------------
    // Yorumlar
    // -------------------------------------------------------------------------

    @GetMapping("/comments")
    public ResponseEntity<PageResultDto<CommentDto>> getComments(
            @PathVariable int mediaId,
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "20") int perPage,
            @AuthenticationPrincipal Long viewerUserId
    ) {
        return ResponseEntity.ok(
                commentService.getComments(mediaId, page, perPage, viewerUserId)
        );
    }

    @PostMapping("/comments")
    public ResponseEntity<CommentDto> createComment(
            @PathVariable int mediaId,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody CreateCommentDto dto
    ) {
        return ResponseEntity.ok(commentService.createComment(mediaId, userId, dto));
    }

    @PutMapping("/comments/{commentId}")
    public ResponseEntity<CommentDto> updateComment(
            @PathVariable int mediaId,
            @PathVariable Long commentId,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody CreateCommentDto dto
    ) {
        return ResponseEntity.ok(commentService.updateComment(commentId, userId, dto));
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable int mediaId,
            @PathVariable Long commentId,
            @AuthenticationPrincipal Long userId,
            @RequestParam(defaultValue = "false") boolean asAdmin
    ) {
        // asAdmin sadece ADMIN rolü tarafından kullanılabilir
        boolean isAdmin = asAdmin; // Spring Security @PreAuthorize ile kontrol aşağıda
        commentService.deleteComment(commentId, userId, false);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/comments/{commentId}/admin")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MOD')")
    public ResponseEntity<Void> adminDeleteComment(
            @PathVariable int mediaId,
            @PathVariable Long commentId,
            @AuthenticationPrincipal Long userId
    ) {
        commentService.deleteComment(commentId, userId, true);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/comments/{commentId}/like")
    public ResponseEntity<Void> likeComment(
            @PathVariable int mediaId,
            @PathVariable Long commentId,
            @AuthenticationPrincipal Long userId,
            @RequestParam(defaultValue = "true") boolean isLike
    ) {
        commentService.likeComment(commentId, userId, isLike);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/comments/{commentId}/like")
    public ResponseEntity<Void> unlikeComment(
            @PathVariable int mediaId,
            @PathVariable Long commentId,
            @AuthenticationPrincipal Long userId
    ) {
        commentService.unlikeComment(commentId, userId);
        return ResponseEntity.noContent().build();
    }

    // -------------------------------------------------------------------------
    // Puanlar
    // -------------------------------------------------------------------------

    @GetMapping("/rating")
    public ResponseEntity<UserRatingDto> getUserRating(
            @PathVariable int mediaId,
            @AuthenticationPrincipal Long userId
    ) {
        return commentService.getUserRating(mediaId, userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/rating")
    public ResponseEntity<UserRatingDto> upsertRating(
            @PathVariable int mediaId,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody UpsertRatingDto dto
    ) {
        return ResponseEntity.ok(commentService.upsertRating(mediaId, userId, dto));
    }

    @DeleteMapping("/rating")
    public ResponseEntity<Void> deleteRating(
            @PathVariable int mediaId,
            @AuthenticationPrincipal Long userId
    ) {
        commentService.deleteRating(mediaId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/score")
    public ResponseEntity<ScoreSummaryDto> getScore(@PathVariable int mediaId) {
        return ResponseEntity.ok(commentService.getScoreSummary(mediaId));
    }
}