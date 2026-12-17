package uz.mylive.planner.shared.ratelimit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class RateLimitConfig {

    /** Valkey-backed by default; {@code app.rate-limit.store=memory} is for tests and single-instance dev only. */
    @Bean
    @ConditionalOnProperty(name = "app.rate-limit.store", havingValue = "redis", matchIfMissing = true)
    public ExpiringStore redisExpiringStore(StringRedisTemplate redis) {
        return new RedisExpiringStore(redis);
    }

    @Bean
    @ConditionalOnProperty(name = "app.rate-limit.store", havingValue = "memory")
    public ExpiringStore inMemoryExpiringStore() {
        return new InMemoryExpiringStore();
    }
}
