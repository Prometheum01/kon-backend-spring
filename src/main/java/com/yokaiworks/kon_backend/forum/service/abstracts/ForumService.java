package com.yokaiworks.kon_backend.forum.service.abstracts;

import com.yokaiworks.kon_backend.forum.model.dto.CategoryDto;
import com.yokaiworks.kon_backend.forum.model.dto.PostDto;
import com.yokaiworks.kon_backend.forum.model.dto.ThreadDtos.*;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;

import java.util.List;

public interface ForumService {

    // -------------------------------------------------------------------------
    // Kategoriler
    // -------------------------------------------------------------------------

    /** Tüm kategoriler — hiyerarşik */
    List<CategoryDto> getCategories();

    // -------------------------------------------------------------------------
    // Thread'ler
    // -------------------------------------------------------------------------

    /** Kategori slug'ına göre thread listesi */
    PageResultDto<ThreadCardDto> getThreadsByCategory(String categorySlug, String sort,
                                                      int page, int perPage, Long viewerUserId);

    /** Media'ya bağlı thread'ler */
    PageResultDto<ThreadCardDto> getThreadsByMedia(int mediaId, int page, int perPage, Long viewerUserId);

    /** Thread detayı */
    ThreadDetailDto getThread(Long threadId, Long viewerUserId);

    /** Thread oluştur */
    ThreadDetailDto createThread(Long userId, CreateThreadDto dto);

    /** Thread güncelle — sadece sahip */
    ThreadDetailDto updateThread(Long threadId, Long userId, CreateThreadDto dto);

    /** Thread sil — sahip veya mod */
    void deleteThread(Long threadId, Long userId, boolean isMod);

    /** Kilitle/aç — mod */
    void lockThread(Long threadId, boolean lock);

    /** Sabitle/kaldır — mod */
    void pinThread(Long threadId, boolean pin);

    /** Beğen */
    void likeThread(Long threadId, Long userId);

    /** Beğeniyi kaldır */
    void unlikeThread(Long threadId, Long userId);

    // -------------------------------------------------------------------------
    // Postlar
    // -------------------------------------------------------------------------

    /** Thread içindeki postlar */
    PageResultDto<PostDto> getPosts(Long threadId, int page, int perPage, Long viewerUserId);

    /** Post yaz */
    PostDto createPost(Long threadId, Long userId, CreatePostDto dto);

    /** Post güncelle — sadece sahip */
    PostDto updatePost(Long postId, Long userId, CreatePostDto dto);

    /** Post sil — sahip veya mod */
    void deletePost(Long postId, Long userId, boolean isMod);

    /** Post beğen */
    void likePost(Long postId, Long userId);

    /** Post beğenisini kaldır */
    void unlikePost(Long postId, Long userId);

    // -------------------------------------------------------------------------
    // İstek DTO'ları
    // -------------------------------------------------------------------------

    record CreateThreadDto(
            String categorySlug,

            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Size(min = 5, max = 300)
            String title,

            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Size(min = 10, max = 50000)
            String body,

            Integer flairId,
            boolean isSpoiler,

            /** İlişkili media ID'leri — opsiyonel, max 5 */
            List<MediaTagRequest> tags
    ) {}

    record MediaTagRequest(
            int     mediaId,
            Integer episode
    ) {}

    record CreatePostDto(
            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Size(min = 1, max = 10000)
            String body,

            boolean isSpoiler,
            Long    quotePostId   // null = alıntı yok
    ) {}
}