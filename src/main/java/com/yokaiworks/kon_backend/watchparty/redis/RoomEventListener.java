package com.yokaiworks.kon_backend.watchparty.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yokaiworks.kon_backend.watchparty.repository.abstracts.WatchPartyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

/**
 * Node.js'ten gelen Redis Pub/Sub eventlerini dinler.
 * Her event tipine göre DB'yi günceller.
 *
 * Kanal: watchparty:events
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoomEventListener implements MessageListener {
    private final WatchPartyRepository watchPartyRepository;
    private final ObjectMapper         objectMapper;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            RoomEvent event = objectMapper.readValue(message.getBody(), RoomEvent.class);
            handleEvent(event);
        } catch (Exception e) {
            log.error("[WatchParty] Event parse hatası: {}", e.getMessage());
        }
    }

    private void handleEvent(RoomEvent event) {
        if (event.type() == null || event.roomId() == null) {
            log.warn("[WatchParty] Geçersiz event: {}", event);
            return;
        }

        log.debug("[WatchParty] Event alındı: type={} roomId={}", event.type(), event.roomId());

        switch (event.type()) {
            case "ROOM_CREATED"           -> handleRoomCreated(event);
            case "ROOM_DELETED"           -> handleRoomDeleted(event);
            case "URL_CHANGED"            -> handleUrlChanged(event);
            case "ROOM_SETTINGS_UPDATED"  -> handleSettingsUpdated(event);
            case "PARTICIPANT_COUNT_CHANGED" -> handleParticipantCount(event);
            default -> log.warn("[WatchParty] Bilinmeyen event tipi: {}", event.type());
        }
    }

    private void handleRoomCreated(RoomEvent event) {
        try {
            Long hostUserId = event.hostUserId() != null
                    ? Long.parseLong(event.hostUserId())
                    : null;

            watchPartyRepository.create(
                    event.roomId(),
                    hostUserId,
                    event.isPublic()    != null ? event.isPublic()    : true,
                    event.hasPassword() != null ? event.hasPassword() : false,
                    event.currentUrl()
            );

            log.info("[WatchParty] Oda oluşturuldu: roomId={} host={}", event.roomId(), hostUserId);
        } catch (Exception e) {
            log.error("[WatchParty] ROOM_CREATED işlenemedi roomId={}: {}", event.roomId(), e.getMessage());
        }
    }

    private void handleRoomDeleted(RoomEvent event) {
        watchPartyRepository.end(event.roomId());
        log.info("[WatchParty] Oda sonlandırıldı: roomId={}", event.roomId());
    }

    private void handleUrlChanged(RoomEvent event) {
        if (event.newUrl() == null) return;
        watchPartyRepository.updateUrl(event.roomId(), event.newUrl());
        log.debug("[WatchParty] URL güncellendi: roomId={}", event.roomId());
    }

    private void handleSettingsUpdated(RoomEvent event) {
        if (event.isPublic() == null || event.hasPassword() == null) return;
        watchPartyRepository.updateSettings(event.roomId(), event.isPublic(), event.hasPassword());
        log.debug("[WatchParty] Ayarlar güncellendi: roomId={}", event.roomId());
    }

    private void handleParticipantCount(RoomEvent event) {
        if (event.count() == null) return;
        watchPartyRepository.updateParticipantCount(event.roomId(), event.count());
    }
}