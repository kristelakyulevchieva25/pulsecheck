
package com.pulsecheck;

import com.pulsecheck.cache.MonitorStatus;
import com.pulsecheck.cache.MonitorStatusCache;
import com.pulsecheck.dto.CreateMonitorRequest;
import com.pulsecheck.dto.MonitorResponse;
import com.pulsecheck.event.IncidentOpenedEvent;
import com.pulsecheck.event.IncidentResolvedEvent;
import com.pulsecheck.service.MonitorService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MonitorStatusTransactionalEventTests {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MonitorService monitorService;

    @Autowired
    private MonitorStatusCache monitorStatusCache;

    private final List<Long> createdMonitorIds = new ArrayList<>();

    private Long createActiveMonitor() {
        CreateMonitorRequest request = new CreateMonitorRequest();
        request.setName("Transactional Event Test Monitor");
        request.setUrl("https://example.com");
        request.setIntervalSeconds(60);
        request.setExpectedStatusCode(200);
        request.setActive(true);

        MonitorResponse created =
                monitorService.createMonitor(request);

        createdMonitorIds.add(created.getId());

        return created.getId();
    }

    @AfterEach
    void cleanUp() {
        for (Long monitorId : createdMonitorIds) {
            monitorStatusCache.deleteStatus(monitorId);
            monitorService.deleteMonitor(monitorId);
        }
    }

    @Test
    void shouldUpdateCacheOnlyAfterIncidentOpenedEventCommits() {

        Long monitorId = createActiveMonitor();

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(
                    new IncidentOpenedEvent(
                            100L,
                            monitorId,
                            "Test incident",
                            Instant.now()
                    )
            );

            assertTrue(
                    monitorStatusCache.getStatus(monitorId).isEmpty(),
                    "Cache should not be updated before transaction commit"
            );
        });

        assertEquals(
                Optional.of(MonitorStatus.DOWN),
                monitorStatusCache.getStatus(monitorId)
        );
    }

    @Test
    void shouldNotUpdateCacheWhenIncidentOpenedEventTransactionRollsBack() {

        Long monitorId = createActiveMonitor();

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(
                    new IncidentOpenedEvent(
                            101L,
                            monitorId,
                            "Test incident",
                            Instant.now()
                    )
            );

            status.setRollbackOnly();
        });

        assertTrue(
                monitorStatusCache.getStatus(monitorId).isEmpty(),
                "Cache should not be updated after transaction rollback"
        );
    }

    @Test
    void shouldExecuteIncidentListenerWhenEventIsPublishedWithoutTransaction() {

        Long monitorId = createActiveMonitor();

        eventPublisher.publishEvent(
                new IncidentOpenedEvent(
                        102L,
                        monitorId,
                        "Test incident",
                        Instant.now()
                )
        );

        assertEquals(
                Optional.of(MonitorStatus.DOWN),
                monitorStatusCache.getStatus(monitorId)
        );
    }

    @Test
    void shouldUpdateCacheAfterIncidentResolvedEventCommits() {

        Long monitorId = createActiveMonitor();

        monitorStatusCache.setStatus(
                monitorId,
                MonitorStatus.DOWN
        );

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(
                    new IncidentResolvedEvent(
                            103L,
                            monitorId,
                            Instant.now()
                    )
            );

            assertEquals(
                    Optional.of(MonitorStatus.DOWN),
                    monitorStatusCache.getStatus(monitorId),
                    "Cache should remain DOWN before transaction commit"
            );
        });

        assertEquals(
                Optional.of(MonitorStatus.UP),
                monitorStatusCache.getStatus(monitorId)
        );
    }
}
