package com.yokaiworks.kon_backend.comment.model.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;

/**
 * Puan response ve request DTO'ları.
 */
public final class RatingDtos {

    private RatingDtos() {}

    /** Kullanıcının verdiği puan */
    public record UserRatingDto(
            int        mediaId,
            BigDecimal overall,
            BigDecimal story,
            BigDecimal animation,
            BigDecimal music,
            BigDecimal characters,
            BigDecimal enjoyment
    ) {}

    /** Puan verme/güncelleme isteği */
    public record UpsertRatingDto(
            @DecimalMin(value = "0.0") @DecimalMax(value = "10.0")
            BigDecimal overall,

            // İleride aktif olacak alt puanlar
            @DecimalMin(value = "0.0") @DecimalMax(value = "10.0")
            BigDecimal story,

            @DecimalMin(value = "0.0") @DecimalMax(value = "10.0")
            BigDecimal animation,

            @DecimalMin(value = "0.0") @DecimalMax(value = "10.0")
            BigDecimal music,

            @DecimalMin(value = "0.0") @DecimalMax(value = "10.0")
            BigDecimal characters,

            @DecimalMin(value = "0.0") @DecimalMax(value = "10.0")
            BigDecimal enjoyment
    ) {}

    /** Media'nın puan özeti */
    public record ScoreSummaryDto(
            Integer    anilistScore,   // 0-100
            Double     malScore,       // 0-10
            BigDecimal konScore,       // 0-10, bizim hesapladığımız
            int        voteCount
    ) {}
}