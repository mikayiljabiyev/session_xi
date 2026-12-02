package test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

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
}