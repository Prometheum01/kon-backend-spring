package com.yokaiworks.kon_backend.profile.controller;

import com.yokaiworks.kon_backend.profile.model.dto.ProfileDto;
import com.yokaiworks.kon_backend.profile.model.dto.UpdateProfileDto;
import com.yokaiworks.kon_backend.profile.service.abstracts.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Profil endpoint'leri.
 *
 * GET  /api/users/{username}          → public profil
 * PUT  /api/users/me                  → kendi profilini güncelle
 * POST /api/users/{username}/follow   → takip et
 * DELETE /api/users/{username}/follow → takibi bırak
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping("/{username}")
    public ResponseEntity<ProfileDto> getProfile(
            @PathVariable String username,
            @AuthenticationPrincipal Long viewerUserId  // null if not logged in
    ) {
        return ResponseEntity.ok(profileService.getProfile(username, viewerUserId));
    }

    @PutMapping("/me")
    public ResponseEntity<ProfileDto> updateProfile(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody UpdateProfileDto dto
    ) {
        return ResponseEntity.ok(profileService.updateProfile(userId, dto));
    }

    @PostMapping("/{username}/follow")
    public ResponseEntity<Void> follow(
            @AuthenticationPrincipal Long userId,
            @PathVariable String username
    ) {
        profileService.follow(userId, username);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{username}/follow")
    public ResponseEntity<Void> unfollow(
            @AuthenticationPrincipal Long userId,
            @PathVariable String username
    ) {
        profileService.unfollow(userId, username);
        return ResponseEntity.ok().build();
    }
}