package com.yokaiworks.kon_backend.watchparty.redis;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RoomEvent(
        String  type,
        String  roomId,
        Object  hostUserId,     // Hem String "1" hem Long 1 kabul eder
        Boolean isPublic,
        Boolean hasPassword,
        String  currentUrl,
        String  newUrl,
        String  title,          // Anime/Bölüm başlığı
        String  thumbnail,      // Anime afiş/thumbnail
        Integer count
) {
    public Long getParsedHostUserId() {
        if (hostUserId == null) return null;
        if (hostUserId instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(hostUserId.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}