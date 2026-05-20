package com.yokaiworks.kon_backend.comment.service.concretes;

import com.yokaiworks.kon_backend.comment.model.dto.CommentDto;
import com.yokaiworks.kon_backend.comment.model.dto.CreateCommentDto;
import com.yokaiworks.kon_backend.comment.model.dto.RatingDtos.*;
import com.yokaiworks.kon_backend.comment.repository.abstracts.CommentRepository;
import com.yokaiworks.kon_backend.comment.repository.abstracts.CommentRepository.CommentData;
import com.yokaiworks.kon_backend.comment.service.abstracts.CommentService;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;

    // -------------------------------------------------------------------------
    // Yorumlar
    // -------------------------------------------------------------------------

    @Override
    public PageResultDto<CommentDto> getComments(int mediaId, int page, int perPage, Long viewerUserId) {
        page    = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 1), 50);
        int offset = (page - 1) * perPage;

        int total = commentRepository.countByMediaId(mediaId);
        List<CommentData> comments = commentRepository.findByMediaId(mediaId, perPage, offset, viewerUserId);

        // Her ana yorum için reply'ları çek
        List<CommentDto> dtos = comments.stream()
                .map(c -> {
                    List<CommentData> replies = commentRepository.findReplies(c.id(), viewerUserId);
                    return toDto(c, replies.stream().map(r -> toDto(r, List.of())).toList());
                })
                .toList();

        return PageResultDto.of(dtos, page, perPage, total);
    }

    @Override
    public CommentDto createComment(int mediaId, Long userId, CreateCommentDto dto) {
        // Reply ise parent var mı kontrol et
        if (dto.parentId() != null) {
            CommentData parent = commentRepository.findById(dto.parentId(), null)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Ana yorum bulunamadı"));

            if (parent.isDeleted()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Silinen yoruma yanıt verilemez");
            }

            // Sadece bir seviye reply — parent'ın kendisi de reply ise reddet
            if (parent.parentId() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Yanıta yanıt verilemez");
            }
        }

        Long id = commentRepository.createComment(
                mediaId, userId, dto.parentId(), dto.body(), dto.isSpoiler()
        );

        return commentRepository.findById(id, userId)
                .map(c -> toDto(c, List.of()))
                .orElseThrow();
    }

    @Override
    public CommentDto updateComment(Long commentId, Long userId, CreateCommentDto dto) {
        CommentData comment = commentRepository.findById(commentId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Yorum bulunamadı"));

        assertOwner(comment, userId);

        if (comment.isDeleted()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Silinen yorum düzenlenemez");
        }

        commentRepository.updateComment(commentId, dto.body(), dto.isSpoiler());

        return commentRepository.findById(commentId, userId)
                .map(c -> toDto(c, List.of()))
                .orElseThrow();
    }

    @Override
    public void deleteComment(Long commentId, Long userId, boolean isAdmin) {
        CommentData comment = commentRepository.findById(commentId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Yorum bulunamadı"));

        if (!isAdmin) {
            assertOwner(comment, userId);
        }

        commentRepository.softDeleteComment(commentId);
    }

    @Override
    public void likeComment(Long commentId, Long userId, boolean isLike) {
        commentRepository.findById(commentId, null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Yorum bulunamadı"));
        commentRepository.upsertLike(commentId, userId, isLike);
    }

    @Override
    public void unlikeComment(Long commentId, Long userId) {
        commentRepository.deleteLike(commentId, userId);
    }

    // -------------------------------------------------------------------------
    // Puanlar
    // -------------------------------------------------------------------------

    @Override
    public Optional<UserRatingDto> getUserRating(int mediaId, Long userId) {
        return commentRepository.findRatingByUserAndMedia(userId, mediaId)
                .map(r -> new UserRatingDto(
                        r.mediaId(), r.overall(), r.story(),
                        r.animation(), r.music(), r.characters(), r.enjoyment()
                ));
    }

    @Override
    public UserRatingDto upsertRating(int mediaId, Long userId, UpsertRatingDto dto) {
        commentRepository.upsertRating(
                userId, mediaId,
                dto.overall(), dto.story(), dto.animation(),
                dto.music(), dto.characters(), dto.enjoyment()
        );

        // Puan özetini güncelle
        commentRepository.recalculateScore(mediaId);

        return commentRepository.findRatingByUserAndMedia(userId, mediaId)
                .map(r -> new UserRatingDto(
                        r.mediaId(), r.overall(), r.story(),
                        r.animation(), r.music(), r.characters(), r.enjoyment()
                ))
                .orElseThrow();
    }

    @Override
    public void deleteRating(int mediaId, Long userId) {
        commentRepository.deleteRating(userId, mediaId);
        commentRepository.recalculateScore(mediaId);
    }

    @Override
    public ScoreSummaryDto getScoreSummary(int mediaId) {
        // Media'nın anilist ve mal skorunu çek
        // Bu bilgi media tablosunda zaten var, direkt oradan alacağız
        // Şimdilik sadece kon skorunu dönüyoruz
        return commentRepository.findScoreSummary(mediaId)
                .map(s -> new ScoreSummaryDto(null, null, s.konScore(), s.voteCount()))
                .orElse(new ScoreSummaryDto(null, null, null, 0));
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private void assertOwner(CommentData comment, Long userId) {
        if (!comment.userId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bu yorum size ait değil");
        }
    }

    private CommentDto toDto(CommentData c, List<CommentDto> replies) {
        return new CommentDto(
                c.id(), c.mediaId(),
                new CommentDto.AuthorDto(c.userId(), c.username(), c.avatarUrl()),
                c.parentId(),
                c.body(),
                c.isSpoiler(), c.isEdited(), c.isDeleted(),
                c.likeCount(), c.dislikeCount(), c.userLike(),
                replies.isEmpty() ? null : replies,
                c.createdAt(), c.updatedAt()
        );
    }
}