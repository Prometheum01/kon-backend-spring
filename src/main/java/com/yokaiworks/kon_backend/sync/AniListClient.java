package com.yokaiworks.kon_backend.sync;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * AniList GraphQL API ile iletişim kuran HTTP client.
 * Rate limit: istekler arası 800ms bekleme (~75 istek/dakika).
 * 429 gelirse 30 saniye bekleyip 3 kez retry yapar.
 */
@Slf4j
@Component
public class AniListClient {
    private static final String ANILIST_URL = "https://graphql.anilist.co";

    private final WebClient webClient;
    private final long delayMs;
    private final AtomicLong lastRequestTime = new AtomicLong(0);

    public AniListClient(
            WebClient.Builder webClientBuilder,
            @Value("${anilist.delay-ms:800}") long delayMs
    ) {
        this.delayMs = delayMs;
        this.webClient = webClientBuilder
                .baseUrl(ANILIST_URL)
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .codecs(config -> config.defaultCodecs().maxInMemorySize(2 * 1024 * 1024))
                .build();
    }

    public Mono<JsonNode> query(String query, Map<String, Object> variables) {
        return applyRateLimit().then(sendRequest(query, variables));
    }

    private Mono<Void> applyRateLimit() {
        return Mono.fromRunnable(() -> {
            long elapsed = System.currentTimeMillis() - lastRequestTime.get();
            if (elapsed < delayMs) {
                try {
                    Thread.sleep(delayMs - elapsed);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            lastRequestTime.set(System.currentTimeMillis());
        });
    }

    private Mono<JsonNode> sendRequest(String query, Map<String, Object> variables) {
        return webClient.post()
                .bodyValue(Map.of("query", query, "variables", variables))
                .retrieve()
                .onStatus(status -> status.value() == 429, response -> {
                    log.warn("AniList rate limit (429), retrying...");
                    return Mono.error(new RateLimitException("429"));
                })
                .onStatus(HttpStatusCode::is4xxClientError, response ->
                        response.bodyToMono(String.class).flatMap(body ->
                                Mono.error(new AniListException("4xx: " + body))
                        )
                )
                .onStatus(HttpStatusCode::is5xxServerError, response ->
                        Mono.error(new AniListException("5xx: " + response.statusCode().value()))
                )
                .bodyToMono(JsonNode.class)
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(30))
                        .filter(ex -> ex instanceof RateLimitException)
                        .doBeforeRetry(s -> log.warn("Retry {}/3", s.totalRetries() + 1))
                )
                .doOnError(e -> !(e instanceof RateLimitException),
                        e -> log.error("AniList request failed: {}", e.getMessage())
                );
    }

    public static class RateLimitException extends RuntimeException {
        public RateLimitException(String message) { super(message); }
    }

    public static class AniListException extends RuntimeException {
        public AniListException(String message) { super(message); }
    }
}