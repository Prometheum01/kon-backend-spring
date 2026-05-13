package com.yokaiworks.kon_backend.sync.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.yokaiworks.kon_backend.sync.anilist.AniListClient;
import com.yokaiworks.kon_backend.sync.anilist.AniListQueries;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tam sync orkestratörü.
 *
 * Akış:
 * 1. AniList'ten pageInfo.total al → kaç media var biliyoruz
 * 2. limit parametresi varsa o kadar, yoksa tümünü çek
 * 3. Media sync bittikten sonra media_sync_status güncelle
 * 4. Karakter sync başlat
 *
 * limit=100 → ilk 100 anime + karakterleri (test)
 * limit=0   → tümü (production)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FullSyncService {

    private final AniListClient        aniListClient;
    private final MediaSyncService     mediaSyncService;
    private final CharacterSyncService characterSyncService;
    private final JdbcTemplate         jdbc;

    private static final int PER_PAGE = 50;

    // Durum takibi
    private final AtomicBoolean          running   = new AtomicBoolean(false);
    private final AtomicReference<String> phase    = new AtomicReference<>("IDLE");
    private final AtomicInteger          processed = new AtomicInteger(0);
    private final AtomicInteger          total     = new AtomicInteger(0);
    private final AtomicInteger          failed    = new AtomicInteger(0);

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Tam sync başlatır.
     *
     * @param limit kaç media çekilecek (0 = tümü)
     * @param types hangi tipler: "ANIME", "MANGA", "BOTH"
     */
    @Async
    public void startFullSync(int limit, String types) {
        if (!running.compareAndSet(false, true)) {
            log.warn("[FullSync] Zaten çalışıyor.");
            return;
        }

        resetCounters();

        try {
            log.info("[FullSync] === TAM SYNC BAŞLADI (limit={}, types={}) ===", limit, types);

            // Aşama 1: Media sync
            phase.set("MEDIA_SYNC");
            if ("BOTH".equals(types) || "ANIME".equals(types)) {
                syncByType("ANIME", limit);
            }
            if ("BOTH".equals(types) || "MANGA".equals(types)) {
                syncByType("MANGA", limit);
            }

            // Aşama 2: Karakter sync
            // Not: media_sync_status her media yazıldığında otomatik ekleniyor
            phase.set("CHARACTER_SYNC");
            log.info("[FullSync] Karakter sync başlatılıyor...");
            characterSyncService.startSync();

            log.info("[FullSync] === TAM SYNC TAMAMLANDI. işlenen={}, başarısız={} ===",
                    processed.get(), failed.get());

        } catch (Exception e) {
            log.error("[FullSync] Kritik hata: {}", e.getMessage(), e);
        } finally {
            running.set(false);
            phase.set("IDLE");
        }
    }

    /**
     * Sadece media sync (karakter/staff olmadan).
     */
    @Async
    public void startMediaSync(int limit, String types) {
        if (!running.compareAndSet(false, true)) {
            log.warn("[MediaSync] Zaten çalışıyor.");
            return;
        }

        resetCounters();

        try {
            phase.set("MEDIA_SYNC");
            log.info("[MediaSync] Başlatıldı (limit={}, types={})", limit, types);

            if ("BOTH".equals(types) || "ANIME".equals(types)) {
                syncByType("ANIME", limit);
            }
            if ("BOTH".equals(types) || "MANGA".equals(types)) {
                syncByType("MANGA", limit);
            }

            log.info("[MediaSync] Tamamlandı. işlenen={}, başarısız={}", processed.get(), failed.get());

        } catch (Exception e) {
            log.error("[MediaSync] Kritik hata: {}", e.getMessage(), e);
        } finally {
            running.set(false);
            phase.set("IDLE");
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    public SyncStatus getStatus() {
        return new SyncStatus(
                running.get(),
                phase.get(),
                processed.get(),
                total.get(),
                failed.get()
        );
    }

    // -------------------------------------------------------------------------
    // Core sync logic
    // -------------------------------------------------------------------------

    private void syncByType(String type, int limit) throws InterruptedException {
        log.info("[MediaSync] {} sync başlıyor...", type);

        // İlk sayfayı çek — total sayıyı öğren
        int totalForType = fetchTotalCount(type);
        if (totalForType == 0) {
            log.warn("[MediaSync] {} için total alınamadı, atlıyoruz.", type);
            return;
        }

        // Kaç tane çekeceğiz?
        int targetCount = (limit > 0) ? Math.min(limit, totalForType) : totalForType;
        int targetPages = (int) Math.ceil((double) targetCount / PER_PAGE);

        total.addAndGet(targetCount);
        log.info("[MediaSync] {} toplam: {} media, hedef: {}, sayfa sayısı: {}",
                type, totalForType, targetCount, targetPages);

        int page = 1;
        while (page <= targetPages) {
            // Bu sayfada kaç tane çekeceğiz?
            int remaining   = targetCount - (page - 1) * PER_PAGE;
            int thisPerPage = Math.min(PER_PAGE, remaining);

            log.info("[MediaSync] {} sayfa {}/{} çekiliyor...", type, page, targetPages);

            try {
                JsonNode response = aniListClient.query(
                        AniListQueries.MEDIA_PAGE,
                        Map.of("page", page, "perPage", thisPerPage, "type", type)
                ).block();

                if (response == null) {
                    log.warn("[MediaSync] Null response sayfa {}, atlıyoruz.", page);
                    page++;
                    continue;
                }

                // AniList errors kontrolü
                JsonNode errors = response.path("errors");
                if (errors.isArray() && !errors.isEmpty()) {
                    log.warn("[MediaSync] AniList errors sayfa {}: {}", page, errors);
                    // Bitmiş sayılır
                    break;
                }

                JsonNode pageNode = response.path("data").path("Page");

                // hasNextPage false ise AniList'in verisi bitti
                boolean hasNext = pageNode.path("pageInfo").path("hasNextPage").asBoolean(false);

                int upserted = mediaSyncService.upsertMediaPage(pageNode);
                processed.addAndGet(upserted);
                failed.addAndGet(thisPerPage - upserted);

                log.debug("[MediaSync] Sayfa {} tamamlandı: {}/{} başarılı",
                        page, upserted, thisPerPage);

                if (!hasNext) {
                    log.info("[MediaSync] {} bitti (hasNextPage=false).", type);
                    break;
                }

                page++;

            } catch (AniListClient.AniListException e) {
                log.warn("[MediaSync] {} sayfa {} başarısız: {} — atlıyoruz.", type, page, e.getMessage());
                // Bir sayfayı atlayıp devam et
                failed.addAndGet(thisPerPage);
                page++;
            }
        }

        log.info("[MediaSync] {} sync tamamlandı.", type);
    }

    /**
     * AniList'ten bu type için toplam media sayısını çeker.
     * Sadece ilk sayfanın pageInfo.total alanını okur.
     */
    private int fetchTotalCount(String type) throws InterruptedException {
        try {
            JsonNode response = aniListClient.query(
                    AniListQueries.MEDIA_PAGE,
                    Map.of("page", 1, "perPage", 1, "type", type)
            ).block();

            if (response == null) return 0;

            int t = response.path("data").path("Page")
                    .path("pageInfo").path("total").asInt(0);
            log.info("[MediaSync] {} AniList total: {}", type, t);
            return t;

        } catch (Exception e) {
            log.error("[MediaSync] Total count alınamadı ({}): {}", type, e.getMessage());
            return 0;
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void resetCounters() {
        processed.set(0);
        total.set(0);
        failed.set(0);
    }

    public record SyncStatus(
            boolean running,
            String  phase,
            int     processed,
            int     total,
            int     failed
    ) {}
}