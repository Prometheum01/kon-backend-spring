package com.yokaiworks.kon_backend.comment.service.abstracts;

import com.yokaiworks.kon_backend.comment.model.dto.CommentDto;
import com.yokaiworks.kon_backend.comment.model.dto.CreateCommentDto;
import com.yokaiworks.kon_backend.comment.model.dto.RatingDtos.*;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;

import java.util.Optional;

public interface CommentService {

    // --- Yorumlar ---

    PageResultDto<CommentDto> getComments(int mediaId, int page, int perPage, Long viewerUserId);

    CommentDto createComment(int mediaId, Long userId, CreateCommentDto dto);

    CommentDto updateComment(Long commentId, Long userId, CreateCommentDto dto);

    void deleteComment(Long commentId, Long userId, boolean isAdmin);

    void likeComment(Long commentId, Long userId, boolean isLike);

    void unlikeComment(Long commentId, Long userId);

    // --- Puanlar ---

    Optional<UserRatingDto> getUserRating(int mediaId, Long userId);

    UserRatingDto upsertRating(int mediaId, Long userId, UpsertRatingDto dto);

    void deleteRating(int mediaId, Long userId);

    ScoreSummaryDto getScoreSummary(int mediaId);
}