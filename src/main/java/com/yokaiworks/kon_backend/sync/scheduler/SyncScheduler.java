package com.yokaiworks.kon_backend.sync.scheduler;

import com.yokaiworks.kon_backend.sync.anilist.AniListClient;
import com.yokaiworks.kon_backend.sync.anilist.AniListQueries;
import com.yokaiworks.kon_backend.sync.service.MediaSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/**
 * Otomatik sync zamanlaması.
 *
 * Günlük delta sync: AniList'te son 25 saatte değişen media'ları günceller.
 * Haftalık: Süresi dolmuş refresh token'ları temizler.
 *
 * DÜZELTİLDİ — dailyDeltaSync() eskiden her güncellenmiş mediaId için
 * AniListQueries.MEDIA_PAGE'i "id" değişkeniyle çağırıyordu. Ama MEDIA_PAGE
 * sorgusu $id diye bir değişken tanımlamıyor, media(...) çağrısında id:
 * filtresi de yok — sadece type ve sort: ID var. Sonuç: bu çağrı, hangi
 * mediaId gönderilirse gönderilsin, her zaman ID sıralamasındaki ilk medyayı
 * çekiyordu. Yani delta sync fiilen hiçbir zaman doğru medyayı
 * güncellemiyordu. Şimdi gerçekten id: $id filtreleyen MEDIA_BY_ID
 * kullanılıyor.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncScheduler {

    private final AniListClient    aniListClient;
    private final MediaSyncService mediaSyncService;
    private final JdbcTemplate     jdbc;

    /**
     * Günlük delta sync — her gün gece 03:00'de çalışır.
     * AniList'te son 25 saatte güncellenmiş media'ları çeker.
     */
    @Scheduled(cron = "0 0 3 * * *")
    public void dailyDeltaSync() {
        log.info("[DeltaSync] Günlük delta sync başladı...");

        // 25 saat önce (1 saat örtüşme — kayıp önlemi)
        int updatedAtGreater = (int) Instant.now().minusSeconds(25 * 3600).getEpochSecond();

        int page = 1;
        int totalUpdated = 0;

        try {
            while (true) {
                var response = aniListClient.query(
                        AniListQueries.UPDATED_MEDIA,
                        Map.of("page", page, "updatedAtGreater", updatedAtGreater)
                ).block();

                if (response == null) break;

                var mediaList = response.path("data").path("Page").path("media");
                if (!mediaList.isArray() || mediaList.isEmpty()) break;

                for (var media : mediaList) {
                    int mediaId = media.path("id").asInt();
                    try {
                        // DÜZELTİLDİ: MEDIA_PAGE yerine gerçekten id: $id
                        // filtreleyen MEDIA_BY_ID kullanılıyor.
                        var fullResponse = aniListClient.query(
                                AniListQueries.MEDIA_BY_ID,
                                Map.of("id", mediaId)
                        ).block();

                        if (fullResponse != null) {
                            var mediaNode = fullResponse.path("data").path("Media");
                            if (!mediaNode.isMissingNode() && !mediaNode.isNull()) {
                                // upsertMediaPage yerine tek media için upsertOneMedia
                                boolean ok = mediaSyncService.upsertOneMedia(mediaNode);
                                if (ok) totalUpdated++;
                            } else {
                                log.warn("[DeltaSync] media={} için AniList'ten veri gelmedi (silinmiş olabilir).", mediaId);
                            }
                        }
                    } catch (Exception e) {
                        log.warn("[DeltaSync] media={} güncellenemedi: {}", mediaId, e.getMessage());
                    }
                }

                boolean hasNext = response.path("data").path("Page")
                        .path("pageInfo").path("hasNextPage").asBoolean(false);
                if (!hasNext) break;
                page++;
            }

            log.info("[DeltaSync] Tamamlandı. {} media güncellendi.", totalUpdated);

        } catch (Exception e) {
            log.error("[DeltaSync] Hata: {}", e.getMessage(), e);
        }
    }

    /**
     * Süresi dolmuş refresh token'ları temizle — her gece 02:00.
     */
    @Scheduled(cron = "0 0 2 * * *")
    public void cleanExpiredTokens() {
        int deleted = jdbc.update("""
                DELETE FROM refresh_tokens
                WHERE expires_at < NOW() OR is_revoked = true
                """);
        if (deleted > 0) {
            log.info("[Cleanup] {} süresi dolmuş token silindi.", deleted);
        }
    }
}