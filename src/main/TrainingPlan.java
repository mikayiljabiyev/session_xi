package main;

import java.util.ArrayList;
import java.util.List;

public class TrainingPlan {
    private SessionRequirements requirements;
    private List<Drill> drills = new ArrayList<>();

    public TrainingPlan(SessionRequirements requirements) {
        this.requirements = requirements;
    }

    public boolean addDrill(Drill drill) {
        if (drill.isCompatible(requirements)) {
            return drills.add(drill);
        }
        return false;
    }

    public List<Drill> getDrills() {
        return List.copyOf(drills);
    }
}
