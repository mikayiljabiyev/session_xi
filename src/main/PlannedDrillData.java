package main;

public record PlannedDrillData(
    String phase,
    DrillData drill,
    int durationMinutes
) {}
