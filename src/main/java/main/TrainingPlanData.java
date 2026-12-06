package main;

import java.util.List;

public record TrainingPlanData(
    SessionRequirementsData requirements,
    List<PlannedDrillData> drills,
    String title,
    String objective
) {}
