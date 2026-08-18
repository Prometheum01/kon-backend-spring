package com.yokaiworks.kon_backend.sync.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.yokaiworks.kon_backend.sync.anilist.AniListClient;
import com.yokaiworks.kon_backend.sync.anilist.AniListQueries;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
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
 *
 * DEĞİŞTİ — Resumable sayfalama:
 * Eskiden bu servis kesinti (bağlantı kopması, rate limit, restart) sonrası
 * her zaman page=1'den başlıyordu. Veri bozulmuyordu (upsert idempotent)
 * ama zaten senkronlanmış sayfaları tekrar çekerek kısıtlı istek bütçesini
 * boşa harcıyordu. Şimdi her sayfa başarıyla işlendikten sonra
 * media_sync_progress tablosuna "son tamamlanan sayfa" yazılıyor, ve
 * syncByType başlarken oradan devam ediyor.
 *
 * ÖNEMLİ: Bu resumable yapı, PER_PAGE (=50) değişmediği sürece güvenlidir.
 * PER_PAGE değiştirilirse eski ilerleme kaydı geçersiz olur — bu durumda
 * ilgili type için resetProgress() çağırılmalı.
 *
 * Sıfırdan doldurmak için (SyncController'daki adımlarla birlikte):
 *   1. TRUNCATE media CASCADE;
 *   2. DELETE /api/admin/sync/progress?type=ANIME  (ve MANGA için tekrar)
 *   3. POST /api/admin/sync/full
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

    /**
     * YENİ — Bir tipin (ANIME/MANGA) ilerleme kaydını sıfırlar.
     * Sıfırdan tam sync yapmadan önce (TRUNCATE sonrası) mutlaka çağrılmalı,
     * yoksa sistem "zaten senkron" sanıp sayfaları atlar.
     */
    public void resetProgress(String type) {
        jdbc.update("DELETE FROM media_sync_progress WHERE sync_type = ?", type);
        log.info("[MediaSync] {} için ilerleme sıfırlandı.", type);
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

        // Kaldığımız yerden devam et
        int lastCompleted = getLastCompletedPage(type);
        int startPage      = lastCompleted + 1;

        if (startPage > targetPages) {
            log.info("[MediaSync] {} zaten hedefe kadar senkron (son tamamlanan sayfa={}, hedef sayfa={}), atlanıyor.",
                    type, lastCompleted, targetPages);
            total.addAndGet(targetCount);
            processed.addAndGet(targetCount);
            return;
        }

        total.addAndGet(targetCount);
        log.info("[MediaSync] {} toplam: {} media, hedef: {}, sayfa sayısı: {}, başlangıç sayfası: {}",
                type, totalForType, targetCount, targetPages, startPage);

        int page = startPage;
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

                // Bu sayfa başarıyla işlendi — ilerlemeyi kaydet.
                // Kesinti olursa bir sonraki çalıştırma buradan devam eder.
                saveProgress(type, page);

                log.debug("[MediaSync] Sayfa {} tamamlandı: {}/{} başarılı",
                        page, upserted, thisPerPage);

                if (!hasNext) {
                    log.info("[MediaSync] {} bitti (hasNextPage=false).", type);
                    break;
                }

                page++;

            } catch (AniListClient.AniListException e) {
                log.warn("[MediaSync] {} sayfa {} başarısız: {} — atlıyoruz.", type, page, e.getMessage());
                // Not: saveProgress() BURADA çağrılmıyor — bu sayfa "tamamlanmadı"
                // sayılır ve bir sonraki full sync çalıştırmasında tekrar denenir.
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
    // YENİ — Resumable ilerleme takibi (media_sync_progress tablosu)
    // -------------------------------------------------------------------------

    private int getLastCompletedPage(String type) {
        List<Integer> result = jdbc.queryForList("""
                SELECT last_page FROM media_sync_progress WHERE sync_type = ?
                """, Integer.class, type);
        return result.isEmpty() ? 0 : result.get(0);
    }

    private void saveProgress(String type, int page) {
        jdbc.update("""
                INSERT INTO media_sync_progress (sync_type, last_page, updated_at)
                VALUES (?, ?, NOW())
                ON CONFLICT (sync_type) DO UPDATE SET
                    last_page  = EXCLUDED.last_page,
                    updated_at = NOW()
                """, type, page);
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