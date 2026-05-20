package com.yokaiworks.kon_backend.forum.model.dto;

import java.util.List;

/**
 * Kategori listesi response'u.
 * Alt kategoriler children alanında gelir.
 */
public record CategoryDto(
        int              id,
        String           name,
        String           slug,
        String           description,
        int              displayOrder,
        boolean          requiresFlair,
        boolean          modOnlyPost,
        int              threadCount,
        List<CategoryDto> children      // Alt kategoriler
) {}