package com.pulsetel.iot.domain.entity;

import com.pulsetel.iot.domain.enums.MetricQuality;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "telemetry_record", indexes = {
        @Index(name = "idx_telemetry_device_metric_time", columnList = "device_id, metric, recorded_at"),
        @Index(name = "idx_telemetry_device_time", columnList = "device_id, recorded_at"),
        @Index(name = "idx_telemetry_recorded_at", columnList = "recorded_at")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TelemetryRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    @Column(nullable = false, length = 64)
    private String metric;

    @Column(name = "metric_value", nullable = false)
    private Double metricValue;

    @Column(length = 16)
    private String unit;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MetricQuality quality;
}
