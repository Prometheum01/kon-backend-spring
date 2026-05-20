package com.yokaiworks.kon_backend.watchparty.repository.abstracts;

import com.yokaiworks.kon_backend.watchparty.model.entity.WatchParty;

import java.util.List;
import java.util.Optional;

public interface WatchPartyRepository {

    /** Aktif public partyleri listele */
    List<WatchParty> findActivePublic(int limit, int offset);
    int countActivePublic();

    /** roomId ile bul */
    Optional<WatchParty> findByRoomId(String roomId);

    /** Yeni party oluştur (ROOM_CREATED eventi) */
    void create(String roomId, Long hostUserId, boolean isPublic, boolean hasPassword, String currentUrl);

    /** Party sil (ROOM_DELETED eventi) */
    void end(String roomId);

    /** URL güncelle (URL_CHANGED eventi) */
    void updateUrl(String roomId, String newUrl);

    /** Ayarları güncelle (ROOM_SETTINGS_UPDATED eventi) */
    void updateSettings(String roomId, boolean isPublic, boolean hasPassword);

    /** Katılımcı sayısını güncelle */
    void updateParticipantCount(String roomId, int count);
}