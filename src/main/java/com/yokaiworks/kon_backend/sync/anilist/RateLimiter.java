package com.yokaiworks.kon_backend.sync.anilist;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Token bucket rate limiter.
 *
 * AniList limiti: 90 istek/dakika.
 * Biz 80 kullanıyoruz — güvenli marj.
 *
 * Nasıl çalışır:
 * - Her istek öncesi acquire() çağrılır
 * - Eğer dakika içinde limit dolmuşsa otomatik bekler
 * - 429 gelince exponential backoff uygular
 */
@Slf4j
@Component
public class RateLimiter {

    private final int    requestsPerMinute;
    private final long   windowMs = 60_000L;

    // Her istek için zaman damgası — sliding window
    private final long[] requestTimestamps;
    private int          head = 0;
    private final Object lock = new Object();

    // 429 backoff durumu
    private volatile long backoffUntil = 0;

    public RateLimiter(
            @Value("${anilist.rate-limit.requests-per-minute:80}") int requestsPerMinute
    ) {
        this.requestsPerMinute  = requestsPerMinute;
        this.requestTimestamps  = new long[requestsPerMinute];
    }

    /**
     * İstek göndermeden önce çağrılır.
     * Gerekirse bekler — limit aşılmaz.
     */
    public void acquire() throws InterruptedException {
        // Önce backoff kontrolü
        long now = System.currentTimeMillis();
        if (now < backoffUntil) {
            long wait = backoffUntil - now;
            log.info("[RateLimit] Backoff aktif, {}ms bekleniyor...", wait);
            Thread.sleep(wait);
        }

        synchronized (lock) {
            now = System.currentTimeMillis();
            long oldest = requestTimestamps[head];
            long windowStart = now - windowMs;

            if (oldest > windowStart) {
                // Pencere dolmuş — en eski isteğin süresi dolana kadar bekle
                long waitMs = oldest - windowStart + 10; // +10ms güvenlik marjı
                log.debug("[RateLimit] Limit doldu, {}ms bekleniyor...", waitMs);
                Thread.sleep(waitMs);
                now = System.currentTimeMillis();
            }

            requestTimestamps[head] = now;
            head = (head + 1) % requestsPerMinute;
        }
    }

    /**
     * 429 gelince çağrılır — exponential backoff başlatır.
     * @param attempt kaçıncı retry (0'dan başlar)
     */
    public void onRateLimitHit(int attempt) {
        long waitMs = (long) Math.min(30_000L * Math.pow(2, attempt), 300_000L); // max 5 dakika
        backoffUntil = System.currentTimeMillis() + waitMs;
        log.warn("[RateLimit] 429 alındı (attempt={}), {}ms backoff başlatıldı", attempt, waitMs);
    }

    /**
     * Başarılı istekten sonra backoff'u sıfırla.
     */
    public void onSuccess() {
        backoffUntil = 0;
    }
}