package com.pulsecheck;

import com.pulsecheck.check.event.CheckCompletedEvent;
import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.Incident;
import com.pulsecheck.entity.IncidentStatus;
import com.pulsecheck.monitor.Monitor;
import com.pulsecheck.monitor.repository.MonitorRepository;
import com.pulsecheck.repository.CheckResultRepository;
import com.pulsecheck.repository.IncidentRepository;
import com.pulsecheck.service.IncidentDetectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class IncidentConcurrencyIntegrationTest {

    @Autowired
    private IncidentDetectionService incidentDetectionService;

    @Autowired
    private MonitorRepository monitorRepository;

    @Autowired
    private CheckResultRepository checkResultRepository;

    @Autowired
    private IncidentRepository incidentRepository;

    @BeforeEach
    void cleanDatabase() {
        incidentRepository.deleteAll();
        checkResultRepository.deleteAll();
        monitorRepository.deleteAll();
    }

    @Test
    void createsOnlyOneOpenIncidentWhenMultipleThreadsProcessFailuresConcurrently() throws Exception {
        Monitor monitor = new Monitor();
        monitor.setName("Concurrency Test Monitor");
        monitor.setUrl("https://example.com/health");
        monitor.setIntervalSeconds(60);
        monitor.setExpectedStatusCode(200);
        monitor.setActive(true);
        Monitor savedMonitor = monitorRepository.saveAndFlush(monitor);

        Instant baseTime = Instant.parse("2026-12-02T12:00:00Z");
        checkResultRepository.saveAllAndFlush(List.of(
                new CheckResult(savedMonitor, false, 503, 150L, baseTime.minus(2, ChronoUnit.SECONDS), "Service Unavailable"),
                new CheckResult(savedMonitor, false, 503, 160L, baseTime.minus(1, ChronoUnit.SECONDS), "Service Unavailable"),
                new CheckResult(savedMonitor, false, 503, 170L, baseTime, "Service Unavailable")
        ));

        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        CheckCompletedEvent event = new CheckCompletedEvent(
                savedMonitor.getId(),
                false,
                503,
                170L,
                baseTime
        );

        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            tasks.add(() -> {
                readyLatch.countDown();
                startLatch.await();
                incidentDetectionService.onCheckCompleted(event);
                return null;
            });
        }

        List<Future<Void>> futures = new ArrayList<>();
        for (Callable<Void> task : tasks) {
            futures.add(executor.submit(task));
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        for (Future<Void> future : futures) {
            future.get(10, TimeUnit.SECONDS);
        }
        executor.shutdown();

        List<Incident> incidents = incidentRepository.findByMonitorId(savedMonitor.getId());
        assertEquals(1, incidents.size(), "Expected exactly one incident to be created under concurrent execution");
        assertEquals(IncidentStatus.OPEN, incidents.get(0).getStatus());
    }
}