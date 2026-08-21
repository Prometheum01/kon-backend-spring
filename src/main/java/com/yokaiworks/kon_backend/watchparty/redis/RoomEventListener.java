package com.yokaiworks.kon_backend.watchparty.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yokaiworks.kon_backend.watchparty.repository.abstracts.WatchPartyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class RoomEventListener implements MessageListener {
    private final WatchPartyRepository watchPartyRepository;
    private final ObjectMapper         objectMapper;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String json = new String(message.getBody(), StandardCharsets.UTF_8);
            log.info("📥 [WatchParty Redis PubSub] Gelen Ham Mesaj: {}", json);

            RoomEvent event = objectMapper.readValue(json, RoomEvent.class);
            handleEvent(event);
        } catch (Exception e) {
            log.error("❌ [WatchParty] Event işleme/parse hatası:", e);
        }
    }

    private void handleEvent(RoomEvent event) {
        if (event.type() == null || event.roomId() == null) {
            log.warn("[WatchParty] Geçersiz event: {}", event);
            return;
        }

        switch (event.type()) {
            case "ROOM_CREATED"              -> handleRoomCreated(event);
            case "ROOM_DELETED"              -> handleRoomDeleted(event);
            case "URL_CHANGED"               -> handleUrlChanged(event);
            case "ROOM_SETTINGS_UPDATED"     -> handleSettingsUpdated(event);
            case "PARTICIPANT_COUNT_CHANGED" -> handleParticipantCount(event);
            default -> log.warn("[WatchParty] Bilinmeyen event tipi: {}", event.type());
        }
    }

    private void handleRoomCreated(RoomEvent event) {
        try {
            Long hostUserId = event.getParsedHostUserId();

            watchPartyRepository.create(
                    event.roomId(),
                    hostUserId,
                    event.isPublic() != null ? event.isPublic() : true,
                    event.hasPassword() != null ? event.hasPassword() : false,
                    event.currentUrl()
            );

            log.info("✅ [WatchParty DB] Postgres'e kaydedildi: roomId={} host={}", event.roomId(), hostUserId);
        } catch (Exception e) {
            log.error("❌ [WatchParty DB] ROOM_CREATED kaydedilemedi roomId={}:", event.roomId(), e);
        }
    }

    private void handleRoomDeleted(RoomEvent event) {
        watchPartyRepository.end(event.roomId());
        log.info("✅ [WatchParty DB] Oda sonlandırıldı: roomId={}", event.roomId());
    }

    private void handleUrlChanged(RoomEvent event) {
        String url = event.newUrl() != null ? event.newUrl() : event.currentUrl();
        if (url == null) return;
        watchPartyRepository.updateUrl(event.roomId(), url);
        log.info("✅ [WatchParty DB] URL güncellendi: roomId={} url={}", event.roomId(), url);
    }

    private void handleSettingsUpdated(RoomEvent event) {
        if (event.isPublic() == null || event.hasPassword() == null) return;
        watchPartyRepository.updateSettings(event.roomId(), event.isPublic(), event.hasPassword());
        log.info("✅ [WatchParty DB] Ayarlar güncellendi: roomId={}", event.roomId());
    }

    private void handleParticipantCount(RoomEvent event) {
        if (event.count() == null) return;
        watchPartyRepository.updateParticipantCount(event.roomId(), event.count());
        log.info("✅ [WatchParty DB] Katılımcı sayısı güncellendi: roomId={} count={}", event.roomId(), event.count());
    }
}