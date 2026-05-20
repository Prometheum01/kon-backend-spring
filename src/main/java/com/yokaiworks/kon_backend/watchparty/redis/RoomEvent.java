package com.yokaiworks.kon_backend.watchparty.redis;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Node.js'ten Redis Pub/Sub üzerinden gelen event modeli.
 *
 * Örnek payloadlar:
 * { "type": "ROOM_CREATED", "roomId": "abc123", "hostUserId": "1", "isPublic": true, "hasPassword": false }
 * { "type": "ROOM_DELETED", "roomId": "abc123" }
 * { "type": "URL_CHANGED",  "roomId": "abc123", "newUrl": "https://crunchyroll.com/..." }
 * { "type": "ROOM_SETTINGS_UPDATED", "roomId": "abc123", "isPublic": false, "hasPassword": true }
 * { "type": "PARTICIPANT_COUNT_CHANGED", "roomId": "abc123", "count": 5 }
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RoomEvent(
        String  type,           // ROOM_CREATED | ROOM_DELETED | URL_CHANGED | ROOM_SETTINGS_UPDATED | PARTICIPANT_COUNT_CHANGED
        String  roomId,
        String  hostUserId,     // ROOM_CREATED'da gelir
        Boolean isPublic,
        Boolean hasPassword,
        String  currentUrl,     // ROOM_CREATED'da opsiyonel
        String  newUrl,         // URL_CHANGED'da gelir
        Integer count           // PARTICIPANT_COUNT_CHANGED'da gelir
) {}
