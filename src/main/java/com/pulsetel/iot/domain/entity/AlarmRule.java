package com.pulsetel.iot.domain.entity;

import com.pulsetel.iot.domain.enums.AlarmSeverity;
import com.pulsetel.iot.domain.enums.RuleOperator;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "alarm_rule")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AlarmRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(name = "device_type", length = 32)
    private String deviceType;

    @Column(nullable = false, length = 64)
    private String metric;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RuleOperator operator;

    @Column(nullable = false)
    private Double threshold;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlarmSeverity severity;

    @Column(name = "cooldown_seconds", nullable = false)
    private Integer cooldownSeconds;

    @Column(nullable = false)
    private Boolean enabled;

    @Column(length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (cooldownSeconds == null) cooldownSeconds = 300;
        if (enabled == null) enabled = true;
    }
}
