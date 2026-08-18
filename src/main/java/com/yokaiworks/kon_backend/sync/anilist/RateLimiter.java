package com.yokaiworks.kon_backend.sync.anilist;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Component
public class RateLimiter {

    private final long intervalMs;

    // Bir sonraki isteğin gönderilebileceği en erken zaman (epoch ms)
    private final AtomicLong nextAllowedTime = new AtomicLong(0);

    // 429 backoff durumu
    private volatile long backoffUntil = 0;

    public RateLimiter(
            @Value("${anilist.rate-limit.interval-ms:3000}") long intervalMs
    ) {
        this.intervalMs = intervalMs;
        log.info("[RateLimit] İstek aralığı: {}ms (yaklaşık dakikada {} istek)",
                intervalMs, 60_000L / intervalMs);
    }

    /**
     * İstek göndermeden önce çağrılır.
     * Gerekirse bekler — limit aşılmaz.
     */
    public void acquire() throws InterruptedException {
        // 1) Backoff kontrolü (429 sonrası aktifse önce onu bekle)
        long now = System.currentTimeMillis();
        if (now < backoffUntil) {
            long wait = backoffUntil - now;
            log.info("[RateLimit] Backoff aktif, {}ms bekleniyor...", wait);
            Thread.sleep(wait);
        }

        // 2) Sıradaki izinli zamanı atomik olarak hesapla ve ilerlet.
        //    accumulateAndGet: yeni_deger = max(eski_deger, simdi) + interval
        //    Bu isteğin planlanan zamanı = yeni_deger - interval
        final long callTime = System.currentTimeMillis();
        long scheduledTime = nextAllowedTime.accumulateAndGet(
                callTime,
                (prevNext, n) -> Math.max(prevNext, n) + intervalMs
        ) - intervalMs;

        long waitMs = scheduledTime - System.currentTimeMillis();
        if (waitMs > 0) {
            Thread.sleep(waitMs);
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