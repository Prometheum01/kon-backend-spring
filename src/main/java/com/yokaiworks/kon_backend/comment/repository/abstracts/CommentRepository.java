package com.yokaiworks.kon_backend.comment.repository.abstracts;

import com.yokaiworks.kon_backend.comment.model.entity.Comment;
import com.yokaiworks.kon_backend.comment.model.entity.MediaRating;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CommentRepository {

    // --- Yorumlar ---

    /** Ana yorumlar (sayfalı, reply'lar dahil değil) */
    List<CommentData> findByMediaId(int mediaId, int limit, int offset, Long viewerUserId);
    int countByMediaId(int mediaId);

    /** Bir ana yorumun reply'ları */
    List<CommentData> findReplies(Long parentId, Long viewerUserId);

    /** Tek yorum */
    Optional<CommentData> findById(Long id, Long viewerUserId);

    /** Yorum oluştur */
    Long createComment(int mediaId, Long userId, Long parentId, String body, boolean isSpoiler);

    /** Yorum güncelle (sadece body ve spoiler) */
    void updateComment(Long id, String body, boolean isSpoiler);

    /** Soft delete */
    void softDeleteComment(Long id);

    // --- Beğeniler ---

    void upsertLike(Long commentId, Long userId, boolean isLike);
    void deleteLike(Long commentId, Long userId);

    // --- Puanlar ---

    Optional<MediaRating> findRatingByUserAndMedia(Long userId, int mediaId);

    void upsertRating(Long userId, int mediaId,
                      BigDecimal overall, BigDecimal story, BigDecimal animation,
                      BigDecimal music, BigDecimal characters, BigDecimal enjoyment);

    void deleteRating(Long userId, int mediaId);

    /** Puan özetini yeniden hesapla */
    void recalculateScore(int mediaId);

    Optional<ScoreSummaryData> findScoreSummary(int mediaId);

    // -------------------------------------------------------------------------
    // İç veri sınıfları
    // -------------------------------------------------------------------------

    record CommentData(
            Long    id,
            int     mediaId,
            Long    userId,
            String  username,
            String  avatarUrl,
            Long    parentId,
            String  body,
            boolean isSpoiler,
            boolean isEdited,
            boolean isDeleted,
            int     likeCount,
            int     dislikeCount,
            Boolean userLike,   // null = giriş yapılmamış
            java.time.OffsetDateTime createdAt,
            java.time.OffsetDateTime updatedAt
    ) {}

    record ScoreSummaryData(
            java.math.BigDecimal konScore,
            int                  voteCount
    ) {}
}