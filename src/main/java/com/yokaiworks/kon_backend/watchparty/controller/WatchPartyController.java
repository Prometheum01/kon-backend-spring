package com.yokaiworks.kon_backend.watchparty.controller;

import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import com.yokaiworks.kon_backend.watchparty.model.dto.WatchPartyDto;
import com.yokaiworks.kon_backend.watchparty.service.abstracts.WatchPartyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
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
}