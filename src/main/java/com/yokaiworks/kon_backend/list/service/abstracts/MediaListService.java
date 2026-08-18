package com.yokaiworks.kon_backend.list.service.abstracts;

import com.yokaiworks.kon_backend.list.model.dto.*;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;

import java.util.List;

public interface MediaListService {

    // --- Standart liste ---

    /** Başkasının listesi — username ile, private gizlenir (sahibi ise dahil edilir) */
    PageResultDto<MediaEntryDto> getListByUsername(String username, Long viewerUserId, String status,
                                                   String type, int page, int perPage);

    /** Kendi listesi — userId ile, private dahil */
    PageResultDto<MediaEntryDto> getMyList(Long userId, String status,
                                           String type, int page, int perPage);

    /** Tek kayıt */
    MediaEntryDto getEntry(Long userId, int mediaId, Long viewerUserId);

    /** Ekle veya güncelle */
    MediaEntryDto upsertEntry(Long userId, int mediaId, UpsertEntryDto dto);

    /** Sil */
    void deleteEntry(Long userId, int mediaId);

    // --- Custom listeler ---

    /** Başkasının custom listeleri — sadece public */
    List<CustomListDto> getCustomListsByUsername(String username, Long viewerUserId);

    /** Kendi custom listeleri — private dahil */
    List<CustomListDto> getMyCustomLists(Long userId);

    /** Username + slug ile liste detayı */
    CustomListDto getCustomListBySlug(String username, String slug, Long viewerUserId);

    /** Custom liste oluştur */
    CustomListDto createCustomList(Long userId, CreateCustomListDto dto);

    /** Custom liste güncelle */
    CustomListDto updateCustomList(Long listId, Long userId, CreateCustomListDto dto);

    /** Custom liste sil */
    void deleteCustomList(Long listId, Long userId);

    /** Listeye media ekle */
    void addToCustomList(Long listId, Long userId, int mediaId, String note);

    /** Listeden media çıkar */
    void removeFromCustomList(Long listId, Long userId, int mediaId);

    /** Custom liste elemanlarını getir */
    PageResultDto<CustomListEntryDto> getCustomListEntries(Long listId, int page, int perPage);

    /** Reaksiyon ekle/güncelle */
    void upsertReaction(Long listId, Long userId, String emoji);

    /** Reaksiyon kaldır */
    void deleteReaction(Long listId, Long userId);
}