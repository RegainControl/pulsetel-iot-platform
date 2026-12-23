package com.pulsetel.iot.domain.entity;

import com.pulsetel.iot.domain.enums.CommandStatus;
import com.pulsetel.iot.domain.enums.CommandType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "device_command", indexes = {
        @Index(name = "idx_command_device_time", columnList = "device_id, issued_at")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DeviceCommand {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "command_id", nullable = false, unique = true, length = 64)
    private String commandId;

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "command_type", nullable = false, length = 64)
    private CommandType commandType;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "payload_json", columnDefinition = "TEXT")
    private String payloadJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private CommandStatus status;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "result_json", columnDefinition = "TEXT")
    private String resultJson;

    @Column(name = "issued_by", length = 64)
    private String issuedBy;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @PrePersist
    void onCreate() {
        if (issuedAt == null) issuedAt = LocalDateTime.now();
        if (status == null) status = CommandStatus.PENDING;
    }
}
