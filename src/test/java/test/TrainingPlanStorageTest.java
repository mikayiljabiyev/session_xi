package test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import main.PlannedDrill;
import main.Drill;
import main.TrainingPlanStorage;
import main.TrainingPlan;
import main.SessionRequirements;

public class TrainingPlanStorageTest {
    @TempDir
    Path tempDirectory;

    @Test
    void saveAndLoadPreservesSession() throws IOException {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 2, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        trainingPlan.setTitle("Title");
        trainingPlan.setObjective("Objective");
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        drill.setInstructions("Original instructions");
        PlannedDrill plannedDrill = new PlannedDrill("Main part", drill, 20);
        trainingPlan.addDrill(plannedDrill);
        PlannedDrill plannedDrillCopy = trainingPlan.addDrillCopy(drill, "Ending", 10);
        plannedDrillCopy.getDrill().setInstructions("Changed instructions");
        TrainingPlanStorage storage = new TrainingPlanStorage();
        Path file = tempDirectory.resolve("session.json");
        storage.save(trainingPlan, file);
        TrainingPlan loaded = storage.load(file);

        // Checking session details
        assertEquals("Title", loaded.getTitle());
        assertEquals("Objective", loaded.getObjective());
        assertEquals(12, loaded.getRequirements().getOutfieldPlayers());
        assertEquals(2, loaded.getRequirements().getGoalkeepers());
        assertEquals(3, loaded.getRequirements().getAvailableMiniGoals());
        assertEquals(2, loaded.getDrills().size());

        //Checking each entry
        for (int i = 0; i < trainingPlan.getDrills().size(); i++) {
            PlannedDrill expected = trainingPlan.getDrills().get(i);
            PlannedDrill actual = loaded.getDrills().get(i);

            assertEquals(expected.getPhase(), actual.getPhase());
            assertEquals(expected.getDurationMinutes(), actual.getDurationMinutes());
            assertEquals(expected.getDrill().getName(), actual.getDrill().getName());
            assertEquals(expected.getDrill().getInstructions(), actual.getDrill().getInstructions());
            assertEquals(expected.getDrill().getId(), actual.getDrill().getId());
            assertEquals(expected.getDrill().getSourceDrillId(), actual.getDrill().getSourceDrillId());
        }
    }
}
