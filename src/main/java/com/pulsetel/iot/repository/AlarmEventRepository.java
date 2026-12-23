package com.pulsetel.iot.repository;

import com.pulsetel.iot.domain.entity.AlarmEvent;
import com.pulsetel.iot.domain.enums.AlarmStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AlarmEventRepository extends JpaRepository<AlarmEvent, Long> {
    List<AlarmEvent> findTop100ByOrderByTriggeredAtDesc();
    List<AlarmEvent> findByStatusOrderByTriggeredAtDesc(AlarmStatus status);
    long countByStatus(AlarmStatus status);
    long countByTriggeredAtAfter(LocalDateTime since);
    Optional<AlarmEvent> findTopByDeviceIdAndRuleIdAndStatusOrderByTriggeredAtDesc(
            String deviceId, Long ruleId, AlarmStatus status);
}
