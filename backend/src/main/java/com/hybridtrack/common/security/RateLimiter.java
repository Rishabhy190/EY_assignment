package com.hybridtrack.common.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.hybridtrack.common.error.ApiException;
import io.github.bucket4j.Bucket;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Token-bucket rate limiting per key (e.g. "login:ip:1.2.3.4", "ping:user:{id}").
 *
 * <p>Buckets live in a bounded Caffeine cache so memory cannot grow without limit. This is per
 * instance; when running several instances, back Bucket4j with Redis (see DESIGN.md §15.3).
 */
@Component
public class RateLimiter {

    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofMinutes(10))
            .maximumSize(100_000)
            .build();

    public void consume(String key, int permitsPerMinute) {
        Bucket bucket = buckets.get(key, k -> Bucket.builder()
                .addLimit(limit -> limit.capacity(permitsPerMinute).refillGreedy(permitsPerMinute, Duration.ofMinutes(1)))
                .build());
        if (!bucket.tryConsume(1)) {
            throw ApiException.tooManyRequests();
        }
    }
}
