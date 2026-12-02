
package com.pulsecheck;

import com.pulsecheck.cache.MonitorStatus;
import com.pulsecheck.cache.MonitorStatusCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MonitorStatusCacheTests {

    private static final List<Long> MONITOR_IDS =
            List.of(990001L, 990002L, 990003L, 990004L, 990005L);

    @Autowired
    private MonitorStatusCache monitorStatusCache;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    void cleanRedisBeforeTests() {
        MONITOR_IDS.forEach(monitorStatusCache::deleteStatus);
    }

    @AfterEach
    void cleanRedisAfterTests() {
        MONITOR_IDS.forEach(monitorStatusCache::deleteStatus);
    }

    @Test
    void shouldStoreAndRetrieveEachMonitorStatus() {

        Long monitorId = 990001L;

        for (MonitorStatus status : MonitorStatus.values()) {

            monitorStatusCache.setStatus(monitorId, status);

            Optional<MonitorStatus> actualStatus =
                    monitorStatusCache.getStatus(monitorId);

            assertEquals(
                    Optional.of(status),
                    actualStatus
            );
        }
    }

    @Test
    void shouldReturnEmptyWhenMonitorStatusDoesNotExist() {

        Long monitorId = 990002L;

        Optional<MonitorStatus> status =
                monitorStatusCache.getStatus(monitorId);

        assertTrue(status.isEmpty());
    }

    @Test
    void shouldDeleteMonitorStatus() {

        Long monitorId = 990003L;

        monitorStatusCache.setStatus(
                monitorId,
                MonitorStatus.UP
        );

        assertEquals(
                Optional.of(MonitorStatus.UP),
                monitorStatusCache.getStatus(monitorId)
        );

        monitorStatusCache.deleteStatus(monitorId);

        assertTrue(
                monitorStatusCache.getStatus(monitorId).isEmpty()
        );
    }

    @Test
    void shouldSetExpirationTimeForCachedStatus() {

        Long monitorId = 990004L;

        monitorStatusCache.setStatus(
                monitorId,
                MonitorStatus.UP
        );

        Long remainingTtl = redisTemplate.getExpire(
                "monitor:status:" + monitorId,
                TimeUnit.SECONDS
        );

        assertNotNull(remainingTtl);
        assertTrue(
                remainingTtl > 0
                        && remainingTtl <= Duration.ofHours(24).getSeconds(),
                "Cached status should expire within 24 hours"
        );
    }

    @Test
    void shouldRemoveUnknownCachedStatus() {

        Long monitorId = 990005L;
        String key = "monitor:status:" + monitorId;

        redisTemplate.opsForValue().set(
                key,
                "INVALID_STATUS"
        );

        Optional<MonitorStatus> status =
                monitorStatusCache.getStatus(monitorId);

        assertTrue(status.isEmpty());
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(key)));
    }
}
