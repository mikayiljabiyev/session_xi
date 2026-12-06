package test;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import main.TrainingPlan;
import main.Drill;
import main.PlannedDrill;
import main.SessionRequirements;


public class TrainingPlanTest {
    @Test
    void returnsZeroDurationForEmptyPlan() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        assertEquals(0, trainingPlan.getTotalDurationMinutes());
    }

    @Test
    void sumsDurationOfPlannedDrills() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);

        assertEquals(25, trainingPlan.getTotalDurationMinutes());
    }

    @Test
    void updatesTotalDurationAfterAddingDrill() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        PlannedDrill third = new PlannedDrill("Main part", drill, 5); // Drill with duration of 5 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);
        assertEquals(25, trainingPlan.getTotalDurationMinutes()); // the duration of the first and second drills are summed (10+15=25)
        trainingPlan.addDrill(third);
        assertEquals(30, trainingPlan.getTotalDurationMinutes()); // the duration of the third drill is summed (25+5=30)
    }

    @Test
    void removesDrillAtGivenIndex() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);
        assertEquals(trainingPlan.getDrills().get(0), trainingPlan.removeDrill(0));
        assertEquals(trainingPlan.getDrills().get(0), second);
    }

    @Test
    void updatesTotalDurationAfterRemovingDrill() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);
        trainingPlan.removeDrill(0);
        assertEquals(15, trainingPlan.getTotalDurationMinutes());
    }

    @Test
    void rejectsInvalidRemovalIndex() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements); // create empty plan
        assertThrows(IndexOutOfBoundsException.class, () -> {
            trainingPlan.removeDrill(0);
        });
    }

    @Test
    void movesDrillForward() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        PlannedDrill third = new PlannedDrill("Main part", drill, 5); // Drill with duration of 5 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);
        trainingPlan.addDrill(third);
        int old_duration = trainingPlan.getTotalDurationMinutes(); // duration before moving a drill
        trainingPlan.moveDrill(0, 2);
        assertEquals(List.of(second, third, first), trainingPlan.getDrills());
        assertEquals(old_duration, trainingPlan.getTotalDurationMinutes());
    }

    @Test
    void movesDrillBackward() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        PlannedDrill third = new PlannedDrill("Main part", drill, 5); // Drill with duration of 5 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);
        trainingPlan.addDrill(third);
        int old_duration = trainingPlan.getTotalDurationMinutes(); // duration before moving a drill
        trainingPlan.moveDrill(2, 0);
        assertEquals(List.of(third, first, second), trainingPlan.getDrills());
        assertEquals(old_duration, trainingPlan.getTotalDurationMinutes());
    }
    
    @Test
    void keepsOrderWhenMovingToSameIndex() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        PlannedDrill third = new PlannedDrill("Main part", drill, 5); // Drill with duration of 5 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);
        trainingPlan.addDrill(third);
        trainingPlan.moveDrill(0, 0);
        assertEquals(List.of(first, second, third), trainingPlan.getDrills());
    }
    
    @Test
    void rejectsInvalidMoveWithoutChangingPlan() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        PlannedDrill third = new PlannedDrill("Main part", drill, 5); // Drill with duration of 5 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);
        trainingPlan.addDrill(third);
        assertThrows(IndexOutOfBoundsException.class, () -> {
            trainingPlan.moveDrill(0, 3);
        });
        assertEquals(List.of(first, second, third), trainingPlan.getDrills());
    }

    @Test
    void updatesPlanTotalAfterChangingDrillDuration() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 3, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 15); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        trainingPlan.addDrill(first);
        trainingPlan.addDrill(second);
        assertEquals(30, trainingPlan.getTotalDurationMinutes());
        first.setDurationMinutes(10);
        assertEquals(25, trainingPlan.getTotalDurationMinutes());
    }

    @Test
    void addsIndependentDrillCopyToPlan() {
        SessionRequirements sessionRequirements = new SessionRequirements(10, 2, 2);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        String phase = "Test";
        int durationMinutes = 15;
        PlannedDrill plannedDrillCopy = trainingPlan.addDrillCopy(drill, phase, durationMinutes);
        assertTrue(trainingPlan.getDrills().contains(plannedDrillCopy));
        assertNotEquals(plannedDrillCopy.getDrill().getId(), drill.getId());
        assertEquals(drill.getId(), plannedDrillCopy.getDrill().getSourceDrillId());
        assertEquals(phase, plannedDrillCopy.getPhase());
        assertEquals(durationMinutes, plannedDrillCopy.getDurationMinutes());
    }

    @Test
    void updatesSessionDetails() {
        SessionRequirements sessionRequirements = new SessionRequirements(10, 2, 2);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        trainingPlan.setTitle("Title");
        trainingPlan.setObjective("Objective");
        assertEquals("Title", trainingPlan.getTitle());
        assertEquals("Objective", trainingPlan.getObjective());
    }

    @Test
    void rejectsNullSessionDetailsWithoutChangingExistingValues() {
        SessionRequirements sessionRequirements = new SessionRequirements(10, 2, 2);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        trainingPlan.setTitle("Title");
        trainingPlan.setObjective("Objective");
        assertThrows(IllegalArgumentException.class, () -> {
            trainingPlan.setTitle(null);
        });
        assertThrows(IllegalArgumentException.class, () -> {
            trainingPlan.setObjective(null);
        });
        assertEquals("Title", trainingPlan.getTitle());
        assertEquals("Objective", trainingPlan.getObjective());
    }
}