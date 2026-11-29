package com.pulsecheck.repository;

import com.pulsecheck.repository.Monitor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitorRepository extends JpaRepository<Monitor, Long> {
}