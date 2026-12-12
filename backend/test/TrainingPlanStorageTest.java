import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import java.util.List;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class TrainingPlanStorageTest {
    @TempDir
    Path tempDirectory;

    @Test
    void saveAndLoadPreservesSession() throws IOException {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 2, 3);
        
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        trainingPlan.setTitle("Title");
        trainingPlan.setObjective("Objective");
        
        DiagramElementData bluePlayer = new DiagramElementData(UUID.randomUUID(), "player", 10.5, 20, "blue", null, null);
        DiagramElementData orangePlayer = new DiagramElementData(UUID.randomUUID(), "player", 25, 40.5, "orange", null, null);
        DiagramElementData movementArrow = new DiagramElementData(UUID.randomUUID(), "movement-arrow", 10, 20, "white", 15.5, -8.0);

        DiagramData diagramData = new DiagramData("half", List.of(bluePlayer, orangePlayer, movementArrow));

        DrillData data = new DrillData(
            UUID.randomUUID(), null, "Test drill", "Original instructions", null, null, 6, 10, 1, 2, 15, 3, true, diagramData
        );

        Drill drill = Drill.restore(data);

        Drill drill2 = new Drill("Instructions only");

        PlannedDrill plannedDrill = new PlannedDrill("Main part", drill, 20);
        trainingPlan.addDrill(plannedDrill);
        
        PlannedDrill plannedDrillCopy = trainingPlan.addDrillCopy(drill, "Ending", 10);
        plannedDrillCopy.getDrill().setInstructions("Changed instructions");

        PlannedDrill plannedDrill2 = new PlannedDrill("Main part", drill2, 15);
        plannedDrill2.getDrill().setInstructions("Instructions");
        trainingPlan.addDrill(plannedDrill2);
       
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
        assertEquals(3, loaded.getDrills().size());
        assertNull(loaded.getDrills().get(2).getDrill().getDiagram());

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
            assertEquals(expected.getDrill().getDiagram(), actual.getDrill().getDiagram());
        }
    }
}
