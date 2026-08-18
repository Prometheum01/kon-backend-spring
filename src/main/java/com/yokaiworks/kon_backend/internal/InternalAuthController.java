package com.yokaiworks.kon_backend.internal;

import com.yokaiworks.kon_backend.auth.service.TokenService;
import com.yokaiworks.kon_backend.profile.repository.abstracts.ProfileRepository;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Node.js'in WebSocket handshake sırasında kullandığı endpoint.
 *
 * GET /api/internal/auth/verify
 * Headers:
 *   Authorization: Bearer <jwt>
 *   X-Internal-Key: <env'den gelen key>
 *
 * Response:
 *   200 → { "id": 1, "username": "testuser", "avatar": null }
 *   401 → JWT geçersiz
 *   403 → InternalKeyFilter tarafından engellenir
 */
@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
public class InternalAuthController {
    private final TokenService      tokenService;
    private final ProfileRepository profileRepository;

    @GetMapping("/auth/verify")
    public ResponseEntity<?> verify(
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(401).body(Map.of("error", "Token eksik"));
        }

        String token = authHeader.substring(7);

        return tokenService.validateAccessToken(token)
                .map(claims -> {
                    Long userId = tokenService.getUserIdFromClaims(claims);
                    return profileRepository.findById(userId)
                            .map(profile -> ResponseEntity.<Map<String, Object>>ok(Map.of(
                                    "id",       profile.id(),
                                    "username", profile.username(),
                                    "avatar",   profile.avatarUrl() != null ? profile.avatarUrl() : ""
                            )))
                            .orElse(ResponseEntity.status(401)
                                    .<Map<String, Object>>body(Map.of("error", "Kullanıcı bulunamadı")));
                })
                .orElse(ResponseEntity.status(401).body(Map.of("error", "Geçersiz token")));
    }
}