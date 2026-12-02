package com.pulsecheck.repository;

import com.pulsecheck.entity.CheckResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface CheckResultRepository extends JpaRepository<CheckResult, Long> {

    // Used by Incident functionality
    List<CheckResult> findByMonitorIdOrderByCheckedAtDesc(Long monitorId);

    // Used by other functionality
    List<CheckResult> findTop3ByMonitorIdOrderByCheckedAtDesc(Long monitorId);

    // Paginated check history with optional date filters
    @Query(
            value = """
                    SELECT cr
                    FROM CheckResult cr
                    WHERE cr.monitor.id = :monitorId
                      AND cr.checkedAt >= COALESCE(:startDate, cr.checkedAt)
                      AND cr.checkedAt <= COALESCE(:endDate, cr.checkedAt)
                    """,
            countQuery = """
                    SELECT COUNT(cr)
                    FROM CheckResult cr
                    WHERE cr.monitor.id = :monitorId
                      AND cr.checkedAt >= COALESCE(:startDate, cr.checkedAt)
                      AND cr.checkedAt <= COALESCE(:endDate, cr.checkedAt)
                    """
    )
    Page<CheckResult> findHistoryByMonitorIdAndOptionalDateRange(
            @Param("monitorId") Long monitorId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable
    );
}
