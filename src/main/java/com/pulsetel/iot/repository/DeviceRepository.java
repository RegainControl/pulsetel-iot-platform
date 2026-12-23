package com.pulsetel.iot.repository;

import com.pulsetel.iot.domain.entity.Device;
import com.pulsetel.iot.domain.enums.DeviceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DeviceRepository extends JpaRepository<Device, Long> {
    Optional<Device> findByDeviceId(String deviceId);
    List<Device> findByStatus(DeviceStatus status);
    long countByStatus(DeviceStatus status);
    boolean existsByDeviceId(String deviceId);
}
