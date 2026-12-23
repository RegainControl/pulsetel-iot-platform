package com.pulsetel.iot.domain.dto;

import com.pulsetel.iot.domain.enums.AlarmSeverity;
import com.pulsetel.iot.domain.enums.RuleOperator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AlarmRuleRequest {
    @NotBlank
    private String name;
    /** null or "ALL" applies to every device type. */
    private String deviceType;
    @NotBlank
    private String metric;
    @NotNull
    private RuleOperator operator;
    @NotNull
    private Double threshold;
    @NotNull
    private AlarmSeverity severity;
    private Integer cooldownSeconds = 300;
    private Boolean enabled = true;
    private String description;
}
