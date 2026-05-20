package com.yokaiworks.kon_backend.forum.model.entity;

/**
 * forum_categories tablosunu temsil eder.
 * Hiyerarşik yapı — parent_id ile alt kategoriler.
 */
public record ForumCategory(
        int     id,
        Integer parentId,
        String  name,
        String  slug,
        String  description,
        int     displayOrder,
        boolean isActive,
        boolean requiresFlair,
        boolean modOnlyPost
) {}