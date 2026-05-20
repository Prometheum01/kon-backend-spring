package com.yokaiworks.kon_backend.forum.repository.abstracts;

import com.yokaiworks.kon_backend.forum.model.entity.ForumCategory;
import com.yokaiworks.kon_backend.forum.model.entity.ForumPost;
import com.yokaiworks.kon_backend.forum.model.entity.ForumThread;

import java.util.List;
import java.util.Optional;

public interface ForumRepository {

    // -------------------------------------------------------------------------
    // Kategoriler
    // -------------------------------------------------------------------------

    List<ForumCategory> findAllCategories();
    Optional<ForumCategory> findCategoryBySlug(String slug);
    int countThreadsByCategory(int categoryId);

    // -------------------------------------------------------------------------
    // Thread'ler
    // -------------------------------------------------------------------------

    /** Kategori slug'ına göre thread listesi */
    List<ThreadData> findThreadsByCategory(int categoryId, String sort,
                                           int limit, int offset, Long viewerUserId);
    int countThreadsByCategory(int categoryId, String status);

    /** Media'ya göre thread listesi */
    List<ThreadData> findThreadsByMedia(int mediaId, int limit, int offset, Long viewerUserId);
    int countThreadsByMedia(int mediaId);

    /** Thread detayı */
    Optional<ThreadData> findThreadById(Long threadId, Long viewerUserId);

    /** Thread oluştur */
    Long createThread(int categoryId, Long userId, Integer flairId,
                      String title, String body, boolean isSpoiler);

    /** Thread güncelle */
    void updateThread(Long threadId, Integer flairId, String title,
                      String body, boolean isSpoiler);

    /** Thread durumu değiştir (LOCKED, OPEN) — mod */
    void updateThreadStatus(Long threadId, String status);

    /** Thread sabitle/kaldır — mod */
    void updateThreadPin(Long threadId, boolean isPinned);

    /** Thread soft delete */
    void softDeleteThread(Long threadId);

    /** View count artır */
    void incrementViewCount(Long threadId);

    // Thread beğeni
    void likeThread(Long threadId, Long userId);
    void unlikeThread(Long threadId, Long userId);

    // Thread tag'leri
    void addThreadTag(Long threadId, int mediaId, Integer episode);
    void removeThreadTags(Long threadId);
    List<ThreadTagData> findTagsByThreadId(Long threadId);

    // -------------------------------------------------------------------------
    // Postlar
    // -------------------------------------------------------------------------

    List<PostData> findPostsByThread(Long threadId, int limit, int offset, Long viewerUserId);
    int countPostsByThread(Long threadId);

    Optional<PostData> findPostById(Long postId, Long viewerUserId);

    Long createPost(Long threadId, Long userId, Long quotePostId,
                    String body, boolean isSpoiler);

    void updatePost(Long postId, String body, boolean isSpoiler);

    void softDeletePost(Long postId);

    void likePost(Long postId, Long userId);
    void unlikePost(Long postId, Long userId);

    // Flair'lar
    List<FlairData> findAllFlairs();

    // -------------------------------------------------------------------------
    // İç veri sınıfları
    // -------------------------------------------------------------------------

    record ThreadData(
            Long    id,
            int     categoryId,
            String  categoryName,
            String  categorySlug,
            Long    userId,
            String  username,
            String  avatarUrl,
            String  userRole,
            Integer flairId,
            String  flairName,
            String  flairColor,
            String  title,
            String  body,
            String  status,
            boolean isPinned,
            boolean isSpoiler,
            int     viewCount,
            int     postCount,
            int     likeCount,
            Boolean isLiked,
            java.time.OffsetDateTime lastPostAt,
            java.time.OffsetDateTime createdAt,
            java.time.OffsetDateTime updatedAt
    ) {}

    record PostData(
            Long    id,
            Long    threadId,
            Long    userId,
            String  username,
            String  avatarUrl,
            String  userRole,
            Long    quotePostId,
            String  quoteUsername,
            String  quoteBodyPreview,
            String  body,
            boolean isSpoiler,
            boolean isEdited,
            boolean isDeleted,
            int     likeCount,
            Boolean isLiked,
            java.time.OffsetDateTime createdAt,
            java.time.OffsetDateTime updatedAt
    ) {}

    record ThreadTagData(
            int     mediaId,
            String  titleRomaji,
            String  titleEnglish,
            String  coverImageMedium,
            Integer episode
    ) {}

    record FlairData(
            int    id,
            String name,
            String color
    ) {}
}