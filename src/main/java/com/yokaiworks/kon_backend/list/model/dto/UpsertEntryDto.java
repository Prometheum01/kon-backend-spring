package com.yokaiworks.kon_backend.list.model.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Listeye ekleme veya güncelleme isteği.
 * status zorunlu, diğerleri opsiyonel.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UpsertEntryDto(
        @NotBlank(message = "Status boş olamaz")
        String status,

        @DecimalMin(value = "0.0", message = "Puan 0'dan küçük olamaz")
        @DecimalMax(value = "10.0", message = "Puan 10'dan büyük olamaz")
        BigDecimal score,

        @Min(value = 0, message = "İlerleme negatif olamaz")
        Integer progress,

        @Min(value = 0)
        Integer progressVolumes,

        @Size(max = 2000, message = "Not en fazla 2000 karakter olabilir")
        String notes,

        Boolean isPrivate,

        @Min(value = 0)
        Integer repeatCount,

        LocalDate startedAt,
        LocalDate finishedAt
) {}