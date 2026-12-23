package com.pulsetel.iot.domain.entity;

import com.pulsetel.iot.domain.enums.SimStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "sim_card")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SimCard {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String iccid;

    @Column(length = 32)
    private String imsi;

    @Column(nullable = false, length = 64)
    private String operator;

    @Column(length = 64)
    private String apn;

    @Column(name = "plan_name", length = 64)
    private String planName;

    @Column(name = "data_limit_mb")
    private Long dataLimitMb;

    @Column(name = "data_used_mb", nullable = false)
    private Long dataUsedMb;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private SimStatus status;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (dataUsedMb == null) dataUsedMb = 0L;
        if (status == null) status = SimStatus.ACTIVE;
    }
}
