package com.yokaiworks.kon_backend.sync.anilist;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * AniList GraphQL API client.
 *
 * Rate limiting RateLimiter sınıfı tarafından yönetilir.
 * 429 gelirse RateLimiter'a bildirilir, backoff başlatılır.
 * Max 3 retry — kalıcı hata olursa AniListException fırlatır.
 */
@Slf4j
@Component
public class AniListClient {

    private static final String ANILIST_URL = "https://graphql.anilist.co";
    private static final int    MAX_RETRIES = 3;

    private final WebClient   webClient;
    private final RateLimiter rateLimiter;

    public AniListClient(WebClient.Builder webClientBuilder, RateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
        this.webClient   = webClientBuilder
                .baseUrl(ANILIST_URL)
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .codecs(config -> config.defaultCodecs().maxInMemorySize(2 * 1024 * 1024))
                .build();
    }

    /**
     * AniList'e GraphQL sorgusu gönderir.
     * Rate limit ve retry yönetimi dahildir.
     */
    public Mono<JsonNode> query(String query, Map<String, Object> variables) {
        return Mono.fromCallable(() -> queryWithRetry(query, variables, 0));
    }

    private JsonNode queryWithRetry(String query, Map<String, Object> variables, int attempt)
            throws Exception {

        if (attempt >= MAX_RETRIES) {
            throw new AniListException("Max retry sayısına ulaşıldı (" + MAX_RETRIES + ")");
        }

        // Rate limit kontrolü — limit dolmuşsa otomatik bekler
        rateLimiter.acquire();

        try {
            JsonNode response = webClient.post()
                    .bodyValue(Map.of("query", query, "variables", variables))
                    .retrieve()
                    .onStatus(status -> status.value() == 429, res -> {
                        rateLimiter.onRateLimitHit(attempt);
                        return Mono.error(new RateLimitException("429"));
                    })
                    .onStatus(HttpStatusCode::is5xxServerError, res ->
                            Mono.error(new AniListException("5xx: " + res.statusCode().value()))
                    )
                    .bodyToMono(JsonNode.class)
                    .block();

            rateLimiter.onSuccess();
            return response;

        } catch (RateLimitException e) {
            log.warn("[AniList] Rate limit, retry {}/{}", attempt + 1, MAX_RETRIES);
            Thread.sleep(Math.min(30_000L * (long) Math.pow(2, attempt), 300_000L));
            return queryWithRetry(query, variables, attempt + 1);

        } catch (AniListException e) {
            throw e;

        } catch (Exception e) {
            if (attempt < MAX_RETRIES - 1) {
                log.warn("[AniList] Hata, retry {}/{}: {}", attempt + 1, MAX_RETRIES, e.getMessage());
                Thread.sleep(5_000L * (attempt + 1));
                return queryWithRetry(query, variables, attempt + 1);
            }
            throw new AniListException("İstek başarısız: " + e.getMessage());
        }
    }

    public static class RateLimitException extends RuntimeException {
        public RateLimitException(String message) { super(message); }
    }

    public static class AniListException extends RuntimeException {
        public AniListException(String message) { super(message); }
    }
}