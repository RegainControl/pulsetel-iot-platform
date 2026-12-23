package com.pulsetel.iot.service;

import com.pulsetel.iot.common.BusinessException;
import com.pulsetel.iot.domain.entity.SimCard;
import com.pulsetel.iot.domain.enums.SimStatus;
import com.pulsetel.iot.repository.DeviceRepository;
import com.pulsetel.iot.repository.SimCardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SimCardService {
    private final SimCardRepository simCardRepository;
    private final DeviceRepository deviceRepository;

    public List<SimCard> list() {
        return simCardRepository.findAll();
    }

    public SimCard getByIccid(String iccid) {
        return simCardRepository.findByIccid(iccid)
                .orElseThrow(() -> new BusinessException(404, "SIM not found: " + iccid));
    }

    @Transactional
    public SimCard updateStatus(String iccid, SimStatus status) {
        SimCard sim = getByIccid(iccid);
        sim.setStatus(status);
        return simCardRepository.save(sim);
    }

    public void consumeDataByDeviceId(String deviceId, double megabytes) {
        deviceRepository.findByDeviceId(deviceId)
                .map(d -> d.getSimId())
                .flatMap(id -> id == null ? Optional.empty() : simCardRepository.findById(id))
                .ifPresent(sim -> consumeData(sim.getIccid(), megabytes));
    }

    /** Increments cellular data usage on each telemetry batch; flips to EXHAUSTED when quota is reached. */
    @Transactional
    public synchronized void consumeData(String iccid, double megabytes) {
        if (iccid == null || iccid.isBlank()) return;
        simCardRepository.findByIccid(iccid).ifPresent(sim -> {
            long used = (sim.getDataUsedMb() == null ? 0L : sim.getDataUsedMb()) + Math.max(1L, Math.round(megabytes));
            sim.setDataUsedMb(used);
            if (sim.getDataLimitMb() != null && used >= sim.getDataLimitMb()
                    && sim.getStatus() == SimStatus.ACTIVE) {
                sim.setStatus(SimStatus.EXHAUSTED);
            }
            simCardRepository.save(sim);
        });
    }
}
