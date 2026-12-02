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

    public PlannedDrill removeDrill(int index) {
        return drills.remove(index);
    }

    public void moveDrill(int fromIndex, int toIndex) {
        if (fromIndex < 0 || fromIndex >= drills.size() || toIndex < 0 || toIndex >= drills.size()) {
                throw new IndexOutOfBoundsException("Invalid index.");
        } else if (fromIndex == toIndex) {
            return;
        }
        PlannedDrill movingDrill = drills.remove(fromIndex);
        drills.add(toIndex, movingDrill);
    }

    public PlannedDrill addDrillCopy(Drill source, String phase, int durationMinutes) {
        Drill drillCopy = source.copyForAdaptation();
        PlannedDrill plannedDrillCopy = new PlannedDrill(phase, drillCopy, durationMinutes);
        drills.add(plannedDrillCopy);
        return plannedDrillCopy;
    }
}
