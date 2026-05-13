package com.yokaiworks.kon_backend.sync;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Sadece "dev" profilinde çalışır.
 * Uygulama açılırken DB boşsa AniList'ten anime çekip doldurur.
 * DB'de zaten veri varsa hiçbir şey yapmaz.
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevSeedRunner implements ApplicationRunner {
    private final AniListClient    aniListClient;
    private final MediaSyncService mediaSyncService;
    private final JdbcTemplate     jdbc;

    @Value("${anilist.seed.pages:10}")
    private int seedPages;

    @Value("${anilist.seed.per-page:50}")
    private int perPage;

    @Override
    public void run(ApplicationArguments args) {
        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM media", Integer.class);
        if (existing != null && existing > 0) {
            log.info("[DevSeed] DB already has {} records, skipping.", existing);
            return;
        }

        log.info("[DevSeed] Starting — {} pages x {} = ~{} anime",
                seedPages, perPage, seedPages * perPage);

        int total = 0;

        for (int page = 1; page <= seedPages; page++) {
            log.info("[DevSeed] Fetching page {}/{}...", page, seedPages);
            try {
                JsonNode response = aniListClient
                        .query(AniListQueries.MEDIA_PAGE, Map.of(
                                "page",    page,
                                "perPage", perPage,
                                "type",    "ANIME"
                        ))
                        .block();

                if (response == null) {
                    log.warn("[DevSeed] Null response on page {}, skipping.", page);
                    continue;
                }

                JsonNode errors = response.path("errors");
                if (errors.isArray() && !errors.isEmpty()) {
                    log.error("[DevSeed] AniList errors on page {}: {}", page, errors);
                    continue;
                }

                JsonNode pageNode = response.path("data").path("Page");
                int upserted = mediaSyncService.upsertMediaPage(pageNode);
                total += upserted;

                log.info("[DevSeed] Page {}: {} records written (total: {})",
                        page, upserted, total);

                boolean hasNext = pageNode.path("pageInfo").path("hasNextPage").asBoolean(false);
                if (!hasNext) {
                    log.info("[DevSeed] No more pages, stopping.");
                    break;
                }

            } catch (Exception e) {
                log.error("[DevSeed] Error on page {}: {}", page, e.getMessage(), e);
            }
        }

        Integer finalCount = jdbc.queryForObject("SELECT COUNT(*) FROM media", Integer.class);
        log.info("[DevSeed] Done. Total in DB: {}", finalCount);
    }
}