package com.pulsetel.iot.repository;

import com.pulsetel.iot.domain.entity.SimCard;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SimCardRepository extends JpaRepository<SimCard, Long> {
    Optional<SimCard> findByIccid(String iccid);
}
