
package com.pulsecheck;

import com.pulsecheck.check.event.CheckCompletedEvent;
import com.pulsecheck.entity.Incident;
import com.pulsecheck.entity.IncidentStatus;
import com.pulsecheck.event.IncidentOpenedEvent;
import com.pulsecheck.event.IncidentResolvedEvent;
import com.pulsecheck.monitor.Monitor;
import com.pulsecheck.monitor.cache.MonitorStatus;
import com.pulsecheck.monitor.cache.MonitorStatusCache;
import com.pulsecheck.monitor.cache.MonitorStatusEventListener;
import com.pulsecheck.monitor.repository.MonitorRepository;
import com.pulsecheck.repository.IncidentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MonitorStatusEventListenerTests {

    private static final Long MONITOR_ID = 1L;

    @Mock
    private MonitorStatusCache monitorStatusCache;

    @Mock
    private MonitorRepository monitorRepository;

    @Mock
    private IncidentRepository incidentRepository;

    @InjectMocks
    private MonitorStatusEventListener eventListener;

    private Monitor monitor;

    @BeforeEach
    void setUp() {
        monitor = new Monitor();

        ReflectionTestUtils.setField(
                monitor,
                "id",
                MONITOR_ID
        );

        monitor.setActive(true);
    }

    private void givenExistingMonitor() {
        when(monitorRepository.findById(MONITOR_ID))
                .thenReturn(Optional.of(monitor));
    }

    @Test
    void shouldSetUpAfterSuccessfulCheckWithoutActiveIncident() {

        givenExistingMonitor();

        when(incidentRepository.findFirstByMonitorIdAndStatusNot(
                MONITOR_ID,
                IncidentStatus.RESOLVED
        )).thenReturn(Optional.empty());

        eventListener.onCheckCompleted(
                new CheckCompletedEvent(
                        MONITOR_ID, true, 200, 120L, Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.UP
        );
    }

    @Test
    void shouldSetDownAfterFailedCheck() {

        givenExistingMonitor();

        when(incidentRepository.findFirstByMonitorIdAndStatusNot(
                MONITOR_ID,
                IncidentStatus.RESOLVED
        )).thenReturn(Optional.empty());

        eventListener.onCheckCompleted(
                new CheckCompletedEvent(
                        MONITOR_ID, false, 500, 120L, Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.DOWN
        );
    }

    @Test
    void shouldRemainDownWhenIncidentIsStillActive() {

        givenExistingMonitor();

        when(incidentRepository.findFirstByMonitorIdAndStatusNot(
                MONITOR_ID,
                IncidentStatus.RESOLVED
        )).thenReturn(Optional.of(new Incident()));

        eventListener.onCheckCompleted(
                new CheckCompletedEvent(
                        MONITOR_ID, true, 200, 120L, Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.DOWN
        );
    }

    @Test
    void shouldSetPausedWhenCheckCompletesForInactiveMonitor() {

        monitor.setActive(false);
        givenExistingMonitor();

        eventListener.onCheckCompleted(
                new CheckCompletedEvent(
                        MONITOR_ID, true, 200, 120L, Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.PAUSED
        );

        verifyNoInteractions(incidentRepository);
    }

    @Test
    void shouldSetDownWhenIncidentOpens() {

        givenExistingMonitor();

        eventListener.onIncidentOpened(
                new IncidentOpenedEvent(
                        10L, MONITOR_ID, "Connection timeout", Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.DOWN
        );
    }

    @Test
    void shouldKeepPausedWhenIncidentOpensForInactiveMonitor() {

        monitor.setActive(false);
        givenExistingMonitor();

        eventListener.onIncidentOpened(
                new IncidentOpenedEvent(
                        10L, MONITOR_ID, "Connection timeout", Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.PAUSED
        );
    }

    @Test
    void shouldSetUpWhenIncidentIsResolvedAndNoOtherIncidentExists() {

        givenExistingMonitor();

        when(incidentRepository.findFirstByMonitorIdAndStatusNot(
                MONITOR_ID,
                IncidentStatus.RESOLVED
        )).thenReturn(Optional.empty());

        eventListener.onIncidentResolved(
                new IncidentResolvedEvent(
                        10L, MONITOR_ID, Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.UP
        );
    }

    @Test
    void shouldRemainDownWhenAnotherIncidentIsStillActive() {

        givenExistingMonitor();

        when(incidentRepository.findFirstByMonitorIdAndStatusNot(
                MONITOR_ID,
                IncidentStatus.RESOLVED
        )).thenReturn(Optional.of(new Incident()));

        eventListener.onIncidentResolved(
                new IncidentResolvedEvent(
                        10L, MONITOR_ID, Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.DOWN
        );
    }

    @Test
    void shouldKeepPausedWhenIncidentIsResolvedForInactiveMonitor() {

        monitor.setActive(false);
        givenExistingMonitor();

        eventListener.onIncidentResolved(
                new IncidentResolvedEvent(
                        10L, MONITOR_ID, Instant.now()
                )
        );

        verify(monitorStatusCache).setStatus(
                MONITOR_ID, MonitorStatus.PAUSED
        );

        verifyNoInteractions(incidentRepository);
    }

    @Test
    void shouldNotUpdateCacheWhenMonitorDoesNotExist() {

        when(monitorRepository.findById(MONITOR_ID))
                .thenReturn(Optional.empty());

        eventListener.onCheckCompleted(
                new CheckCompletedEvent(
                        MONITOR_ID, true, 200, 120L, Instant.now()
                )
        );

        verifyNoInteractions(monitorStatusCache);
        verifyNoInteractions(incidentRepository);
    }
}
