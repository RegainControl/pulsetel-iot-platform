package com.pulsetel.iot.repository;

import com.pulsetel.iot.domain.entity.AlarmRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AlarmRuleRepository extends JpaRepository<AlarmRule, Long> {
    List<AlarmRule> findAllByEnabledTrue();
}
