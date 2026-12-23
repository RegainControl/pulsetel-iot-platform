package com.pulsetel.iot.repository;

import com.pulsetel.iot.domain.entity.DeviceCommand;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DeviceCommandRepository extends JpaRepository<DeviceCommand, Long> {
    Optional<DeviceCommand> findByCommandId(String commandId);
    List<DeviceCommand> findTop100ByOrderByIssuedAtDesc();
    List<DeviceCommand> findByDeviceIdOrderByIssuedAtDesc(String deviceId);
}
