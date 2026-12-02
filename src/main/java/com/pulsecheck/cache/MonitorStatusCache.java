package com.pulsecheck.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
public class MonitorStatusCache {

    private static final Logger log =
            LoggerFactory.getLogger(MonitorStatusCache.class);

    private static final String KEY_PREFIX = "monitor:status:";

    private final StringRedisTemplate redisTemplate;
    private final Duration statusTtl;

    public MonitorStatusCache(
            StringRedisTemplate redisTemplate,
            @Value("${pulsecheck.cache.monitor-status-ttl:24h}")
            Duration statusTtl
    ) {
        this.redisTemplate = redisTemplate;
        this.statusTtl = statusTtl;
    }

    public void setStatus(Long monitorId, MonitorStatus status) {

        try {
            redisTemplate.opsForValue().set(
                    buildKey(monitorId),
                    status.name(),
                    statusTtl
            );
        } catch (DataAccessException ex) {
            log.warn(
                    "Could not cache status for monitor {}. Redis may be unavailable.",
                    monitorId,
                    ex
            );
        }
    }

    public Optional<MonitorStatus> getStatus(Long monitorId) {

        try {
            String status = redisTemplate.opsForValue()
                    .get(buildKey(monitorId));

            if (status == null) {
                return Optional.empty();
            }

            try {
                return Optional.of(MonitorStatus.valueOf(status));
            } catch (IllegalArgumentException ex) {
                log.warn(
                        "Unknown cached status '{}' for monitor {}. Removing invalid value.",
                        status,
                        monitorId
                );

                deleteStatus(monitorId);

                return Optional.empty();
            }

        } catch (DataAccessException ex) {
            log.warn(
                    "Could not read cached status for monitor {}. Redis may be unavailable.",
                    monitorId,
                    ex
            );

            return Optional.empty();
        }
    }

    public void deleteStatus(Long monitorId) {

        try {
            redisTemplate.delete(buildKey(monitorId));
        } catch (DataAccessException ex) {
            log.warn(
                    "Could not delete cached status for monitor {}. Redis may be unavailable.",
                    monitorId,
                    ex
            );
        }
    }

    private String buildKey(Long monitorId) {
        return KEY_PREFIX + monitorId;
    }
}
