
package com.pulsecheck;

import com.pulsecheck.cache.MonitorStatus;
import com.pulsecheck.cache.MonitorStatusCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MonitorStatusCacheFailureTests {

    private static final Long MONITOR_ID = 1L;

    @Mock
    private StringRedisTemplate redisTemplate;

    private MonitorStatusCache monitorStatusCache;

    @BeforeEach
    void setUp() {
        monitorStatusCache = new MonitorStatusCache(
                redisTemplate,
                Duration.ofHours(24)
        );
    }

    @Test
    void shouldNotThrowWhenRedisIsUnavailableWhileSettingStatus() {

        when(redisTemplate.opsForValue())
                .thenThrow(new DataAccessResourceFailureException(
                        "Redis is unavailable"
                ));

        assertDoesNotThrow(() ->
                monitorStatusCache.setStatus(
                        MONITOR_ID,
                        MonitorStatus.UP
                )
        );
    }

    @Test
    void shouldReturnEmptyWhenRedisIsUnavailableWhileGettingStatus() {

        when(redisTemplate.opsForValue())
                .thenThrow(new DataAccessResourceFailureException(
                        "Redis is unavailable"
                ));

        assertTrue(
                monitorStatusCache.getStatus(MONITOR_ID).isEmpty()
        );
    }

    @Test
    void shouldNotThrowWhenRedisIsUnavailableWhileDeletingStatus() {

        doThrow(new DataAccessResourceFailureException(
                "Redis is unavailable"
        )).when(redisTemplate).delete("monitor:status:" + MONITOR_ID);

        assertDoesNotThrow(() ->
                monitorStatusCache.deleteStatus(MONITOR_ID)
        );
    }
}
