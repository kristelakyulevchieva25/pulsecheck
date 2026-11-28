
package com.pulsecheck;

import com.pulsecheck.monitor.MonitorNotFoundException;
import com.pulsecheck.monitor.MonitorService;
import com.pulsecheck.monitor.cache.MonitorStatus;
import com.pulsecheck.monitor.cache.MonitorStatusCache;
import com.pulsecheck.monitor.dto.CreateMonitorRequest;
import com.pulsecheck.monitor.dto.MonitorResponse;
import com.pulsecheck.monitor.dto.UpdateMonitorRequest;
import com.pulsecheck.monitor.repository.MonitorRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class MonitorServiceTests {

    @Autowired
    private MonitorService monitorService;

    @Autowired
    private MonitorRepository monitorRepository;

    @Autowired
    private MonitorStatusCache monitorStatusCache;

    private final Set<Long> monitorIdsForCleanup = new HashSet<>();

    private CreateMonitorRequest createRequest() {
        CreateMonitorRequest request = new CreateMonitorRequest();
        request.setName("Test Monitor");
        request.setUrl("https://example.com");
        request.setIntervalSeconds(60);
        request.setExpectedStatusCode(200);
        request.setActive(true);

        return request;
    }

    private UpdateMonitorRequest updateRequest() {
        UpdateMonitorRequest request = new UpdateMonitorRequest();
        request.setName("Updated Monitor");
        request.setUrl("https://updated-example.com");
        request.setIntervalSeconds(300);
        request.setExpectedStatusCode(200);
        request.setActive(false);

        return request;
    }

    private MonitorResponse createMonitor(CreateMonitorRequest request) {
        MonitorResponse response = monitorService.createMonitor(request);
        monitorIdsForCleanup.add(response.getId());

        return response;
    }

    @AfterEach
    void cleanRedisAfterTests() {
        monitorIdsForCleanup.forEach(monitorStatusCache::deleteStatus);
        monitorIdsForCleanup.clear();
    }

    @Test
    void shouldCreateMonitor() {

        MonitorResponse response =
                createMonitor(createRequest());

        assertNotNull(response.getId());
        assertEquals("Test Monitor", response.getName());
        assertEquals("https://example.com", response.getUrl());
        assertEquals(60, response.getIntervalSeconds());
        assertTrue(response.isActive());
    }

    @Test
    void shouldGetAllMonitors() {

        createMonitor(createRequest());

        List<MonitorResponse> monitors =
                monitorService.getAllMonitors();

        assertTrue(
                monitors.stream()
                        .anyMatch(m -> "Test Monitor".equals(m.getName()))
        );
    }

    @Test
    void shouldGetMonitorById() {

        MonitorResponse created =
                createMonitor(createRequest());

        MonitorResponse found =
                monitorService.getMonitorById(created.getId());

        assertEquals(created.getId(), found.getId());
        assertEquals("Test Monitor", found.getName());
    }

    @Test
    void shouldUpdateMonitor() {

        MonitorResponse created =
                createMonitor(createRequest());

        MonitorResponse updated =
                monitorService.updateMonitor(
                        created.getId(),
                        updateRequest()
                );

        assertEquals(created.getId(), updated.getId());
        assertEquals("Updated Monitor", updated.getName());
        assertEquals("https://updated-example.com", updated.getUrl());
        assertEquals(300, updated.getIntervalSeconds());
        assertFalse(updated.isActive());

        assertEquals(
                MonitorStatus.PAUSED,
                monitorStatusCache.getStatus(created.getId()).orElseThrow()
        );
    }

    @Test
    void shouldDeleteMonitor() {

        MonitorResponse created =
                createMonitor(createRequest());

        monitorService.deleteMonitor(created.getId());

        assertFalse(
                monitorRepository.existsById(created.getId())
        );

        assertTrue(
                monitorStatusCache.getStatus(created.getId()).isEmpty()
        );
    }

    @Test
    void shouldThrowExceptionWhenMonitorDoesNotExist() {

        assertThrows(
                MonitorNotFoundException.class,
                () -> monitorService.getMonitorEntity(-1L)
        );
    }

    @Test
    void shouldSetPausedStatusWhenMonitorIsCreatedInactive() {

        CreateMonitorRequest request = createRequest();
        request.setActive(false);

        MonitorResponse created = createMonitor(request);

        assertEquals(
                MonitorStatus.PAUSED,
                monitorStatusCache.getStatus(created.getId()).orElseThrow()
        );
    }

    @Test
    void shouldSetPausedStatusWhenMonitorIsDeactivated() {

        MonitorResponse created =
                createMonitor(createRequest());

        MonitorResponse updated =
                monitorService.updateMonitor(
                        created.getId(),
                        updateRequest()
                );

        assertFalse(updated.isActive());

        assertEquals(
                MonitorStatus.PAUSED,
                monitorStatusCache.getStatus(created.getId()).orElseThrow()
        );
    }

    @Test
    void shouldDeletePausedStatusWhenMonitorIsReactivated() {

        CreateMonitorRequest createRequest = createRequest();
        createRequest.setActive(false);

        MonitorResponse created = createMonitor(createRequest);

        assertEquals(
                MonitorStatus.PAUSED,
                monitorStatusCache.getStatus(created.getId()).orElseThrow()
        );

        UpdateMonitorRequest updateRequest = updateRequest();
        updateRequest.setActive(true);

        MonitorResponse updated =
                monitorService.updateMonitor(
                        created.getId(),
                        updateRequest
                );

        assertTrue(updated.isActive());

        assertTrue(
                monitorStatusCache.getStatus(created.getId()).isEmpty()
        );
    }

    @Test
    void shouldDeleteCachedStatusWhenMonitorIsDeleted() {

        CreateMonitorRequest request = createRequest();
        request.setActive(false);

        MonitorResponse created = createMonitor(request);

        assertEquals(
                MonitorStatus.PAUSED,
                monitorStatusCache.getStatus(created.getId()).orElseThrow()
        );

        monitorService.deleteMonitor(created.getId());

        assertTrue(
                monitorStatusCache.getStatus(created.getId()).isEmpty()
        );
    }
}
