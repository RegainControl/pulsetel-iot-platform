package com.pulsetel.iot.controller;

import com.pulsetel.iot.common.ApiResponse;
import com.pulsetel.iot.domain.entity.SimCard;
import com.pulsetel.iot.domain.enums.SimStatus;
import com.pulsetel.iot.service.SimCardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/sims")
@RequiredArgsConstructor
@Tag(name = "Telecom SIM Inventory", description = "Cellular ICCID/IMSI inventory, APN and data quota tracking")
public class SimCardController {
    private final SimCardService simCardService;

    @GetMapping
    @Operation(summary = "List all SIM cards with usage and quota")
    public ApiResponse<List<SimCard>> list() {
        List<SimCard> sims = simCardService.list();
        return ApiResponse.ok(sims, sims.size());
    }

    @GetMapping("/{iccid}")
    @Operation(summary = "Get SIM by ICCID")
    public ApiResponse<SimCard> get(@PathVariable String iccid) {
        return ApiResponse.ok(simCardService.getByIccid(iccid));
    }

    @PatchMapping("/{iccid}/status")
    @PreAuthorize("hasRole('ADMIN') or hasRole('OPERATOR')")
    @Operation(summary = "Change SIM lifecycle status")
    public ApiResponse<SimCard> updateStatus(@PathVariable String iccid, @RequestParam SimStatus status) {
        return ApiResponse.ok(simCardService.updateStatus(iccid, status));
    }
}
