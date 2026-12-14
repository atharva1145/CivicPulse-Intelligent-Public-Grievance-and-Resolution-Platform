package com.civicpulse.model;

public enum Severity {
    LOW(1.25),
    MEDIUM(1.0),
    HIGH(0.75),
    CRITICAL(0.5);

    private final double slaMultiplier;

    Severity(double slaMultiplier) {
        this.slaMultiplier = slaMultiplier;
    }

    public double getSlaMultiplier() {
        return slaMultiplier;
    }
}
