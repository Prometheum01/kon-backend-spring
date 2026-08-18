package com.yokaiworks.kon_backend.forum.controller;

import com.yokaiworks.kon_backend.forum.model.dto.CategoryDto;
import com.yokaiworks.kon_backend.forum.model.dto.PostDto;
import com.yokaiworks.kon_backend.forum.model.dto.ThreadDtos.*;
import com.yokaiworks.kon_backend.forum.service.abstracts.ForumService;
import com.yokaiworks.kon_backend.forum.service.abstracts.ForumService.*;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Forum endpoint'leri.
 *
 * Kategoriler:
 * GET /api/forum/categories → tüm kategoriler
 *
 * Thread'ler:
 * GET /api/forum/categories/{slug}/threads → thread listesi
 * GET /api/forum/threads/{threadId} → thread detayı
 * POST /api/forum/threads → thread oluştur
 * PUT /api/forum/threads/{threadId} → güncelle
 * DELETE /api/forum/threads/{threadId} → sil
 * POST /api/forum/threads/{threadId}/like → beğen
 * DELETE /api/forum/threads/{threadId}/like → beğeniyi kaldır
 * POST /api/forum/threads/{threadId}/lock → kilitle (mod)
 * POST /api/forum/threads/{threadId}/pin → sabitle (mod)
 *
 * Media'ya özel:
 * GET /api/media/{mediaId}/threads → anime forumu
 *
 * Postlar:
 * GET /api/forum/threads/{threadId}/posts → post listesi
 * POST /api/forum/threads/{threadId}/posts → post yaz
 * PUT /api/forum/posts/{postId} → güncelle
 * DELETE /api/forum/posts/{postId} → sil
 * POST /api/forum/posts/{postId}/like → beğen
 * DELETE /api/forum/posts/{postId}/like → beğeniyi kaldır
 */
@RestController
@RequiredArgsConstructor
public class ForumController {

        private final ForumService forumService;

        // -------------------------------------------------------------------------
        // Kategoriler
        // -------------------------------------------------------------------------

        @GetMapping("/api/forum/categories")
        public ResponseEntity<List<CategoryDto>> getCategories() {
                return ResponseEntity.ok(forumService.getCategories());
        }

        // -------------------------------------------------------------------------
        // Thread'ler
        // -------------------------------------------------------------------------

        @GetMapping("/api/forum/categories/{slug}/threads")
        public ResponseEntity<PageResultDto<ThreadCardDto>> getThreadsByCategory(
                        @PathVariable String slug,
                        @RequestParam(defaultValue = "latest") String sort,
                        @RequestParam(defaultValue = "1") int page,
                        @RequestParam(defaultValue = "20") int perPage,
                        @AuthenticationPrincipal Long viewerUserId) {
                return ResponseEntity.ok(
                                forumService.getThreadsByCategory(slug, sort, page, perPage, viewerUserId));
        }

        @GetMapping("/api/media/{mediaId}/threads")
        public ResponseEntity<PageResultDto<ThreadCardDto>> getThreadsByMedia(
                        @PathVariable int mediaId,
                        @RequestParam(defaultValue = "1") int page,
                        @RequestParam(defaultValue = "20") int perPage,
                        @AuthenticationPrincipal Long viewerUserId) {
                return ResponseEntity.ok(
                                forumService.getThreadsByMedia(mediaId, page, perPage, viewerUserId));
        }

        @GetMapping("/api/forum/threads/{threadId}")
        public ResponseEntity<ThreadDetailDto> getThread(
                        @PathVariable Long threadId,
                        @AuthenticationPrincipal Long viewerUserId) {
                return ResponseEntity.ok(forumService.getThread(threadId, viewerUserId));
        }

        @PostMapping("/api/forum/threads")
        public ResponseEntity<ThreadDetailDto> createThread(
                        @AuthenticationPrincipal Long userId,
                        @Valid @RequestBody CreateThreadDto dto) {
                return ResponseEntity.ok(forumService.createThread(userId, dto));
        }

        @PutMapping("/api/forum/threads/{threadId}")
        public ResponseEntity<ThreadDetailDto> updateThread(
                        @PathVariable Long threadId,
                        @AuthenticationPrincipal Long userId,
                        @Valid @RequestBody CreateThreadDto dto) {
                return ResponseEntity.ok(forumService.updateThread(threadId, userId, dto));
        }

        @DeleteMapping("/api/forum/threads/{threadId}")
        public ResponseEntity<Void> deleteThread(
                        @PathVariable Long threadId,
                        @AuthenticationPrincipal Long userId) {
                forumService.deleteThread(threadId, userId, false);
                return ResponseEntity.noContent().build();
        }

        @DeleteMapping("/api/forum/threads/{threadId}/mod")
        @PreAuthorize("hasAnyRole('MOD','ADMIN')")
        public ResponseEntity<Void> modDeleteThread(
                        @PathVariable Long threadId,
                        @AuthenticationPrincipal Long userId) {
                forumService.deleteThread(threadId, userId, true);
                return ResponseEntity.noContent().build();
        }

        @PostMapping("/api/forum/threads/{threadId}/like")
        public ResponseEntity<Void> likeThread(
                        @PathVariable Long threadId,
                        @AuthenticationPrincipal Long userId) {
                forumService.likeThread(threadId, userId);
                return ResponseEntity.ok().build();
        }

        @DeleteMapping("/api/forum/threads/{threadId}/like")
        public ResponseEntity<Void> unlikeThread(
                        @PathVariable Long threadId,
                        @AuthenticationPrincipal Long userId) {
                forumService.unlikeThread(threadId, userId);
                return ResponseEntity.noContent().build();
        }

        @PostMapping("/api/forum/threads/{threadId}/lock")
        @PreAuthorize("hasAnyRole('MOD','ADMIN')")
        public ResponseEntity<Void> lockThread(
                        @PathVariable Long threadId,
                        @RequestParam(defaultValue = "true") boolean lock) {
                forumService.lockThread(threadId, lock);
                return ResponseEntity.ok().build();
        }

        @PostMapping("/api/forum/threads/{threadId}/pin")
        @PreAuthorize("hasAnyRole('MOD','ADMIN')")
        public ResponseEntity<Void> pinThread(
                        @PathVariable Long threadId,
                        @RequestParam(defaultValue = "true") boolean pin) {
                forumService.pinThread(threadId, pin);
                return ResponseEntity.ok().build();
        }

        // -------------------------------------------------------------------------
        // Postlar
        // -------------------------------------------------------------------------

        @GetMapping("/api/forum/threads/{threadId}/posts")
        public ResponseEntity<PageResultDto<PostDto>> getPosts(
                        @PathVariable Long threadId,
                        @RequestParam(defaultValue = "1") int page,
                        @RequestParam(defaultValue = "20") int perPage,
                        @AuthenticationPrincipal Long viewerUserId) {
                return ResponseEntity.ok(
                                forumService.getPosts(threadId, page, perPage, viewerUserId));
        }

        @PostMapping("/api/forum/threads/{threadId}/posts")
        public ResponseEntity<PostDto> createPost(
                        @PathVariable Long threadId,
                        @AuthenticationPrincipal Long userId,
                        @Valid @RequestBody CreatePostDto dto) {
                return ResponseEntity.ok(forumService.createPost(threadId, userId, dto));
        }

        @PutMapping("/api/forum/posts/{postId}")
        public ResponseEntity<PostDto> updatePost(
                        @PathVariable Long postId,
                        @AuthenticationPrincipal Long userId,
                        @Valid @RequestBody CreatePostDto dto) {
                return ResponseEntity.ok(forumService.updatePost(postId, userId, dto));
        }

        @DeleteMapping("/api/forum/posts/{postId}")
        public ResponseEntity<Void> deletePost(
                        @PathVariable Long postId,
                        @AuthenticationPrincipal Long userId) {
                forumService.deletePost(postId, userId, false);
                return ResponseEntity.noContent().build();
        }

        @DeleteMapping("/api/forum/posts/{postId}/mod")
        @PreAuthorize("hasAnyRole('MOD','ADMIN')")
        public ResponseEntity<Void> modDeletePost(
                        @PathVariable Long postId,
                        @AuthenticationPrincipal Long userId) {
                forumService.deletePost(postId, userId, true);
                return ResponseEntity.noContent().build();
        }

        @PostMapping("/api/forum/posts/{postId}/like")
        public ResponseEntity<Void> likePost(
                        @PathVariable Long postId,
                        @AuthenticationPrincipal Long userId) {
                forumService.likePost(postId, userId);
                return ResponseEntity.ok().build();
        }

        @DeleteMapping("/api/forum/posts/{postId}/like")
        public ResponseEntity<Void> unlikePost(
                        @PathVariable Long postId,
                        @AuthenticationPrincipal Long userId) {
                forumService.unlikePost(postId, userId);
                return ResponseEntity.noContent().build();
        }
}