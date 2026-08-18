package com.yokaiworks.kon_backend.list.repository.abstracts;

import com.yokaiworks.kon_backend.list.model.entity.UserMediaEntry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MediaListRepository {

    // --- Standart liste ---

    /** Username ile liste (sayfalı, status ve type filtreli) */
    List<UserMediaEntry> findByUsername(String username, String status,
                                        String type, boolean includePrivate, int limit, int offset);
    int countByUsername(String username, String status, String type, boolean includePrivate);

    /** userId ile liste — internal kullanım için */
    List<UserMediaEntry> findByUserId(Long userId, String status, int limit, int offset);
    int countByUserId(Long userId, String status);

    /** Tek kayıt */
    Optional<UserMediaEntry> findByUserAndMedia(Long userId, int mediaId);

    /** Ekle veya güncelle */
    UserMediaEntry upsertEntry(Long userId, int mediaId, String status,
                               BigDecimal score, Integer progress, Integer progressVolumes,
                               String notes, Boolean isPrivate, Integer repeatCount,
                               LocalDate startedAt, LocalDate finishedAt);

    /** Sil */
    void deleteEntry(Long userId, int mediaId);

    // --- Custom listeler ---

    /** Username ile custom listeler */
    List<CustomListData> findCustomListsByUsername(String username, boolean includePrivate);

    /** userId ile — internal */
    List<CustomListData> findCustomListsByUserId(Long userId, boolean includePrivate);

    /** ID ile */
    Optional<CustomListData> findCustomListById(Long listId);

    /** Username + slug ile */
    Optional<CustomListData> findCustomListByUsernameAndSlug(String username, String slug);

    Long createCustomList(Long userId, String name, String slug, String description,
                          boolean isPublic, String coverImageUrl);
    void updateCustomList(Long listId, String name, String slug, String description,
                          boolean isPublic, String coverImageUrl);
    void deleteCustomList(Long listId);

    /** Slug benzersizlik kontrolü */
    boolean slugExistsForUser(Long userId, String slug, Long excludeListId);

    // Custom liste entry'leri
    List<CustomListEntryData> findEntriesByListId(Long listId, int limit, int offset);
    int countEntriesByListId(Long listId);
    void addToCustomList(Long listId, int mediaId, String note);
    void removeFromCustomList(Long listId, int mediaId);

    // Reaksiyonlar
    List<ReactionData> findReactionsByListId(Long listId);
    void upsertReaction(Long listId, Long userId, String emoji);
    void deleteReaction(Long listId, Long userId);

    // -------------------------------------------------------------------------
    // İç veri sınıfları
    // -------------------------------------------------------------------------

    record CustomListData(
            Long    id,
            Long    userId,
            String  ownerUsername,
            String  name,
            String  slug,
            String  description,
            boolean isPublic,
            String  coverImageUrl,
            int     entryCount,
            java.time.OffsetDateTime createdAt,
            java.time.OffsetDateTime updatedAt
    ) {}

    record CustomListEntryData(
            int    mediaId,
            String note,
            String titleRomaji,
            String titleEnglish,
            String coverImageMedium,
            String coverColor,
            String type,
            String format,
            String status
    ) {}

    record ReactionData(
            String emoji,
            int    count,
            Long   userId
    ) {}
}