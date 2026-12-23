package com.pulsetel.iot.domain.entity;

import com.pulsetel.iot.domain.enums.AlarmSeverity;
import com.pulsetel.iot.domain.enums.AlarmStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "alarm_event", indexes = {
        @Index(name = "idx_alarm_device_status", columnList = "device_id, status, triggered_at"),
        @Index(name = "idx_alarm_triggered_at", columnList = "triggered_at")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AlarmEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id")
    private Long ruleId;

    @Column(name = "rule_name", length = 128)
    private String ruleName;

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    @Column(nullable = false, length = 64)
    private String metric;

    @Column(name = "observed_value", nullable = false)
    private Double observedValue;

    @Column(nullable = false)
    private Double threshold;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlarmSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlarmStatus status;

    @Column(length = 512)
    private String message;

    @Column(name = "triggered_at", nullable = false)
    private LocalDateTime triggeredAt;

    @Column(name = "acknowledged_by", length = 64)
    private String acknowledgedBy;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @PrePersist
    void onCreate() {
        if (status == null) status = AlarmStatus.ACTIVE;
        if (triggeredAt == null) triggeredAt = LocalDateTime.now();
    }
}
