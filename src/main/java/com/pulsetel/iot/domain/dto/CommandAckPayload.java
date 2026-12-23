package com.pulsetel.iot.domain.dto;

import com.pulsetel.iot.domain.enums.CommandStatus;
import lombok.Data;
import java.util.HashMap;
import java.util.Map;

/** Device acknowledgement published to iot/v1/{deviceId}/command/ack. */
@Data
public class CommandAckPayload {
    private String commandId;
    private CommandStatus status;
    private Map<String, Object> result = new HashMap<>();
}
