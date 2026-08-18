package com.yokaiworks.kon_backend.watchparty.controller;

import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import com.yokaiworks.kon_backend.watchparty.model.dto.WatchPartyDto;
import com.yokaiworks.kon_backend.watchparty.service.abstracts.WatchPartyService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * WatchParty public endpoint'leri.
 * Extension bu endpoint'leri kullanmaz — sadece site frontend'i için.
 *
 * GET /api/watchparties          → aktif public partyler
 * GET /api/watchparties/{roomId} → tek party detayı
 */
@RestController
@RequestMapping("/api/watchparties")
@RequiredArgsConstructor
public class WatchPartyController {
    private final WatchPartyService watchPartyService;

    @GetMapping
    public ResponseEntity<PageResultDto<WatchPartyDto>> getActiveParties(
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "20") int perPage
    ) {
        return ResponseEntity.ok(watchPartyService.getActiveParties(page, perPage));
    }

    @GetMapping("/{roomId}")
    public ResponseEntity<WatchPartyDto> getParty(@PathVariable String roomId) {
        return ResponseEntity.ok(watchPartyService.getParty(roomId));
    }

    @Autowired
    private org.springframework.data.redis.core.StringRedisTemplate stringRedisTemplate;

    // Geçici test — WatchPartyController'a ekle
    @PostMapping("/test")
    public ResponseEntity<String> testRedis() {
        stringRedisTemplate.convertAndSend("watchparty:events",
                "{\"type\":\"ROOM_CREATED\",\"roomId\":\"test-redis-1\",\"hostUserId\":\"1\",\"isPublic\":true,\"hasPassword\":false}");
        return ResponseEntity.ok("Redis'e mesaj gönderildi");
    }
}