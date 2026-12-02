
package com.pulsecheck;

import com.pulsecheck.cache.MonitorStatus;
import com.pulsecheck.cache.MonitorStatusCache;
import com.pulsecheck.dto.CreateMonitorRequest;
import com.pulsecheck.dto.MonitorResponse;
import com.pulsecheck.dto.UpdateMonitorRequest;
import com.pulsecheck.repository.MonitorRepository;
import com.pulsecheck.service.MonitorService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MonitorServiceCacheTests {

    @Autowired
    private MonitorService monitorService;

    @Autowired
    private MonitorRepository monitorRepository;

    @Autowired
    private MonitorStatusCache monitorStatusCache;

    private final List<Long> createdMonitorIds = new ArrayList<>();

    private CreateMonitorRequest createRequest(boolean active) {
        CreateMonitorRequest request = new CreateMonitorRequest();
        request.setName("Cache Test Monitor");
        request.setUrl("https://example.com");
        request.setIntervalSeconds(60);
        request.setExpectedStatusCode(200);
        request.setActive(active);

        return request;
    }

    private UpdateMonitorRequest updateRequest(boolean active) {
        UpdateMonitorRequest request = new UpdateMonitorRequest();
        request.setName("Updated Cache Test Monitor");
        request.setUrl("https://example.com");
        request.setIntervalSeconds(300);
        request.setExpectedStatusCode(200);
        request.setActive(active);

        return request;
    }

    @AfterEach
    void cleanUp() {
        for (Long monitorId : createdMonitorIds) {
            if (monitorRepository.existsById(monitorId)) {
                monitorService.deleteMonitor(monitorId);
            }

            monitorStatusCache.deleteStatus(monitorId);
        }
    }

    @Test
    void shouldCachePausedStatusWhenInactiveMonitorIsCreated() {

        MonitorResponse created =
                monitorService.createMonitor(createRequest(false));

        createdMonitorIds.add(created.getId());

        assertEquals(
                Optional.of(MonitorStatus.PAUSED),
                monitorStatusCache.getStatus(created.getId())
        );
    }

    @Test
    void shouldCachePausedStatusWhenActiveMonitorBecomesInactive() {

        MonitorResponse created =
                monitorService.createMonitor(createRequest(true));

        createdMonitorIds.add(created.getId());

        monitorService.updateMonitor(
                created.getId(),
                updateRequest(false)
        );

        assertEquals(
                Optional.of(MonitorStatus.PAUSED),
                monitorStatusCache.getStatus(created.getId())
        );
    }

    @Test
    void shouldDeleteCachedStatusWhenInactiveMonitorBecomesActive() {

        MonitorResponse created =
                monitorService.createMonitor(createRequest(false));

        createdMonitorIds.add(created.getId());

        assertEquals(
                Optional.of(MonitorStatus.PAUSED),
                monitorStatusCache.getStatus(created.getId())
        );

        monitorService.updateMonitor(
                created.getId(),
                updateRequest(true)
        );

        assertTrue(
                monitorStatusCache.getStatus(created.getId()).isEmpty()
        );
    }

    @Test
    void shouldDeleteCachedStatusWhenMonitorIsDeleted() {

        MonitorResponse created =
                monitorService.createMonitor(createRequest(false));

        createdMonitorIds.add(created.getId());

        assertEquals(
                Optional.of(MonitorStatus.PAUSED),
                monitorStatusCache.getStatus(created.getId())
        );

        monitorService.deleteMonitor(created.getId());

        assertFalse(
                monitorRepository.existsById(created.getId())
        );

        assertTrue(
                monitorStatusCache.getStatus(created.getId()).isEmpty()
        );
    }
}
