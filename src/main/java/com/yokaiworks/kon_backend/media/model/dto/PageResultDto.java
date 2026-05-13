package com.yokaiworks.kon_backend.media.model.dto;

import java.util.List;

/**
 * Generic sayfalama wrapper'ı.
 * Tüm liste endpoint'lerinde kullanılır.
 *
 * Örnek response:
 * {
 *   "data": [...],
 *   "page": 1,
 *   "perPage": 20,
 *   "total": 500,
 *   "totalPages": 25,
 *   "hasNextPage": true
 * }
 */
public record PageResultDto<T>(
        List<T> data,
        int page,
        int perPage,
        int total,
        int totalPages,
        boolean hasNextPage
) {
    public static <T> PageResultDto<T> of(List<T> data, int page, int perPage, int total) {
        int totalPages = (int) Math.ceil((double) total / perPage);
        boolean hasNextPage = page < totalPages;
        return new PageResultDto<>(data, page, perPage, total, totalPages, hasNextPage);
    }
}