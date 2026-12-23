package com.pulsetel.iot.domain.enums;

public enum AlarmSeverity {
    CRITICAL(4), MAJOR(3), MINOR(2), WARNING(1);

    private final int rank;

    AlarmSeverity(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }
}
