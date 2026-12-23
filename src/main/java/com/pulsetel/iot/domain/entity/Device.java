package com.pulsetel.iot.domain.entity;

import com.pulsetel.iot.domain.enums.DeviceStatus;
import com.pulsetel.iot.domain.enums.DeviceType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "device")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Device {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false, unique = true, length = 64)
    private String deviceId;

    @Column(nullable = false, length = 128)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false, length = 32)
    private DeviceType deviceType;

    @Column(length = 64)
    private String model;

    @Column(name = "firmware_version", length = 64)
    private String firmwareVersion;

    @Column(name = "site_id")
    private Long siteId;

    @Column(name = "sim_id")
    private Long simId;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private DeviceStatus status;

    @Column(name = "last_seen")
    private LocalDateTime lastSeen;

    @Column(name = "signal_dbm")
    private Integer signalDbm;

    @Column(name = "battery_pct")
    private Integer batteryPct;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (status == null) status = DeviceStatus.OFFLINE;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
