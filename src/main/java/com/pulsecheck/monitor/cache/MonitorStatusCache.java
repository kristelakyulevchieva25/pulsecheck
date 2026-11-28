package com.pulsecheck.monitor.cache;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class MonitorStatusCache {

    private static final String KEY_PREFIX = "monitor:status:";

    private final StringRedisTemplate redisTemplate;

    public MonitorStatusCache(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void setStatus(Long monitorId, MonitorStatus status) {
        redisTemplate.opsForValue().set(
                buildKey(monitorId),
                status.name()
        );
    }

    public Optional<MonitorStatus> getStatus(Long monitorId) {

        String status = redisTemplate.opsForValue()
                .get(buildKey(monitorId));

        if (status == null) {
            return Optional.empty();
        }

        return Optional.of(MonitorStatus.valueOf(status));
    }

    public void deleteStatus(Long monitorId) {
        redisTemplate.delete(buildKey(monitorId));
    }

    private String buildKey(Long monitorId) {
        return KEY_PREFIX + monitorId;
    }
}