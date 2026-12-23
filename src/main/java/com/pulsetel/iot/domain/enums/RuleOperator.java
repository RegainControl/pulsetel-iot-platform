package com.pulsetel.iot.domain.enums;

public enum RuleOperator {
    GT, GTE, LT, LTE, EQ;

    public boolean evaluate(double observed, double threshold) {
        return switch (this) {
            case GT -> observed > threshold;
            case GTE -> observed >= threshold;
            case LT -> observed < threshold;
            case LTE -> observed <= threshold;
            case EQ -> Double.compare(observed, threshold) == 0;
        };
    }
}
