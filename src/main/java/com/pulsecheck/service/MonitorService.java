package com.pulsecheck.service;

import com.pulsecheck.cache.MonitorStatus;
import com.pulsecheck.cache.MonitorStatusCache;
import com.pulsecheck.dto.CreateMonitorRequest;
import com.pulsecheck.dto.MonitorResponse;
import com.pulsecheck.dto.UpdateMonitorRequest;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.exception.MonitorNotFoundException;
import com.pulsecheck.mapper.MonitorMapper;
import com.pulsecheck.repository.MonitorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

@Service
@Transactional
public class MonitorService {

    private final MonitorRepository monitorRepository;
    private final MonitorMapper monitorMapper;
    private final MonitorStatusCache monitorStatusCache;

    public MonitorService(
            MonitorRepository monitorRepository,
            MonitorMapper monitorMapper,
            MonitorStatusCache monitorStatusCache
    ) {
        this.monitorRepository = monitorRepository;
        this.monitorMapper = monitorMapper;
        this.monitorStatusCache = monitorStatusCache;
    }

    public MonitorResponse createMonitor(CreateMonitorRequest request) {
        Monitor monitor = monitorMapper.toEntity(request);

        Monitor savedMonitor = monitorRepository.save(monitor);

        if (!savedMonitor.isActive()) {
            executeAfterCommit(() ->
                    monitorStatusCache.setStatus(
                            savedMonitor.getId(),
                            MonitorStatus.PAUSED
                    )
            );
        }

        return monitorMapper.toResponse(savedMonitor);
    }

    @Transactional(readOnly = true)
    public List<MonitorResponse> getAllMonitors() {
        return monitorRepository.findAll()
                .stream()
                .map(monitorMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public MonitorResponse getMonitorById(Long id) {
        Monitor monitor = getMonitorEntity(id);

        return monitorMapper.toResponse(monitor);
    }

    public MonitorResponse updateMonitor(
            Long id,
            UpdateMonitorRequest request
    ) {
        Monitor monitor = getMonitorEntity(id);
        boolean wasActive = monitor.isActive();

        monitorMapper.updateEntity(request, monitor);

        Monitor updatedMonitor = monitorRepository.save(monitor);

        if (!updatedMonitor.isActive()) {
            executeAfterCommit(() ->
                    monitorStatusCache.setStatus(
                            updatedMonitor.getId(),
                            MonitorStatus.PAUSED
                    )
            );
        } else if (!wasActive) {
            executeAfterCommit(() ->
                    monitorStatusCache.deleteStatus(updatedMonitor.getId())
            );
        }

        return monitorMapper.toResponse(updatedMonitor);
    }

    public void deleteMonitor(Long id) {
        Monitor monitor = getMonitorEntity(id);

        monitorRepository.delete(monitor);

        executeAfterCommit(() ->
                monitorStatusCache.deleteStatus(id)
        );
    }

    @Transactional(readOnly = true)
    public Monitor getMonitorEntity(Long id) {
        return monitorRepository.findById(id)
                .orElseThrow(() ->
                        new MonitorNotFoundException(id)
                );
    }

    private void executeAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            action.run();
                        }
                    }
            );
        } else {
            action.run();
        }
    }
}
