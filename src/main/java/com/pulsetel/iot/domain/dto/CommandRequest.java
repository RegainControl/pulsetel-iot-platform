package com.pulsetel.iot.domain.dto;

import com.pulsetel.iot.domain.enums.CommandType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.HashMap;
import java.util.Map;

@Data
public class CommandRequest {
    @NotBlank
    private String deviceId;
    @NotNull
    private CommandType commandType;
    private Map<String, Object> payload = new HashMap<>();
}
