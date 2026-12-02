package com.pulsecheck.cache;

import com.pulsecheck.check.event.CheckCompletedEvent;
import com.pulsecheck.entity.IncidentStatus;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.event.IncidentOpenedEvent;
import com.pulsecheck.event.IncidentResolvedEvent;
import com.pulsecheck.repository.IncidentRepository;
import com.pulsecheck.repository.MonitorRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class MonitorStatusEventListener {

    private final MonitorStatusCache monitorStatusCache;
    private final MonitorRepository monitorRepository;
    private final IncidentRepository incidentRepository;

    public MonitorStatusEventListener(
            MonitorStatusCache monitorStatusCache,
            MonitorRepository monitorRepository,
            IncidentRepository incidentRepository
    ) {
        this.monitorStatusCache = monitorStatusCache;
        this.monitorRepository = monitorRepository;
        this.incidentRepository = incidentRepository;
    }

    @EventListener
    public void onCheckCompleted(CheckCompletedEvent event) {

        Monitor monitor = findMonitor(event.monitorId());

        if (monitor == null) {
            return;
        }

        if (!monitor.isActive()) {
            monitorStatusCache.setStatus(
                    event.monitorId(),
                    MonitorStatus.PAUSED
            );
            return;
        }

        boolean hasActiveIncident =
                incidentRepository.findFirstByMonitorIdAndStatusNot(
                        event.monitorId(),
                        IncidentStatus.RESOLVED
                ).isPresent();

        MonitorStatus status =
                !event.success() || hasActiveIncident
                        ? MonitorStatus.DOWN
                        : MonitorStatus.UP;

        monitorStatusCache.setStatus(event.monitorId(), status);
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true
    )
    public void onIncidentOpened(IncidentOpenedEvent event) {

        Monitor monitor = findMonitor(event.monitorId());

        if (monitor == null) {
            return;
        }

        monitorStatusCache.setStatus(
                event.monitorId(),
                monitor.isActive()
                        ? MonitorStatus.DOWN
                        : MonitorStatus.PAUSED
        );
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true
    )
    public void onIncidentResolved(IncidentResolvedEvent event) {

        Monitor monitor = findMonitor(event.monitorId());

        if (monitor == null) {
            return;
        }

        if (!monitor.isActive()) {
            monitorStatusCache.setStatus(
                    event.monitorId(),
                    MonitorStatus.PAUSED
            );
            return;
        }

        boolean hasActiveIncident =
                incidentRepository.findFirstByMonitorIdAndStatusNot(
                        event.monitorId(),
                        IncidentStatus.RESOLVED
                ).isPresent();

        monitorStatusCache.setStatus(
                event.monitorId(),
                hasActiveIncident
                        ? MonitorStatus.DOWN
                        : MonitorStatus.UP
        );
    }

    private Monitor findMonitor(Long monitorId) {
        return monitorRepository.findById(monitorId)
                .orElse(null);
    }
}
