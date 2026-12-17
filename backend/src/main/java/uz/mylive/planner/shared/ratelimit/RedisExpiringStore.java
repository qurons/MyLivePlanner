package uz.mylive.planner.shared.ratelimit;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Optional;

public class RedisExpiringStore implements ExpiringStore {

    private final StringRedisTemplate redis;

    public RedisExpiringStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean putIfAbsent(String key, String value, Duration ttl) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, value, ttl));
    }

    @Override
    public void put(String key, String value, Duration ttl) {
        redis.opsForValue().set(key, value, ttl);
    }

    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(redis.opsForValue().get(key));
    }

    @Override
    public long increment(String key, Duration ttl) {
        Long value = redis.opsForValue().increment(key);
        long v = value == null ? 1 : value;
        if (v == 1) {
            redis.expire(key, ttl);
        }
        return v;
    }

    @Override
    public void delete(String key) {
        redis.delete(key);
    }
}
