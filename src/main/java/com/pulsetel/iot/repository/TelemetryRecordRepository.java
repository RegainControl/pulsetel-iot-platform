package com.pulsetel.iot.repository;

import com.pulsetel.iot.domain.entity.TelemetryRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TelemetryRecordRepository extends JpaRepository<TelemetryRecord, Long> {

    Optional<TelemetryRecord> findTopByDeviceIdAndMetricOrderByRecordedAtDesc(String deviceId, String metric);

    List<TelemetryRecord> findTop100ByOrderByRecordedAtDesc();

    List<TelemetryRecord> findByDeviceIdAndRecordedAtBetweenOrderByRecordedAtAsc(
            String deviceId, LocalDateTime from, LocalDateTime to);

    List<TelemetryRecord> findByDeviceIdAndMetricAndRecordedAtBetweenOrderByRecordedAtAsc(
            String deviceId, String metric, LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT t.metric AS metric, AVG(t.metricValue) AS avgValue,
                   MIN(t.metricValue) AS minValue, MAX(t.metricValue) AS maxValue,
                   COUNT(t.id) AS samples
            FROM TelemetryRecord t
            WHERE t.recordedAt >= :from
            GROUP BY t.metric
            """)
    List<MetricAggregate> aggregateSince(@Param("from") LocalDateTime from);

    interface MetricAggregate {
        String getMetric();
        Double getAvgValue();
        Double getMinValue();
        Double getMaxValue();
        Long getSamples();
    }
}
