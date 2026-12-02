CREATE UNIQUE INDEX idx_incidents_single_active_per_monitor
    ON incidents (monitor_id)
    WHERE status IN ('OPEN', 'ACKNOWLEDGED');