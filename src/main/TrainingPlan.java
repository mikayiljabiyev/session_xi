package main;

import java.util.ArrayList;
import java.util.List;

public class TrainingPlan {
    private SessionRequirements requirements;
    private List<PlannedDrill> drills = new ArrayList<>();

    public TrainingPlan(SessionRequirements requirements) {
        this.requirements = requirements;
    }

    public boolean addDrill(PlannedDrill plannedDrill) {
        return drills.add(plannedDrill);
    }

    public List<PlannedDrill> getDrills() {
        return List.copyOf(drills);
    }

    public int getTotalDurationMinutes() {
        int total = 0;
        for (int i = 0; i < drills.size(); i++) {
            total += drills.get(i).getDurationMinutes();
        }
        return total;
    }
}
