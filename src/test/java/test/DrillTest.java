package test;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import main.Drill;
import main.SessionRequirements;

public class DrillTest {
    @Test
    void acceptsSessionWithExactlyEnoughMiniGoals(){
        Drill drill = new Drill("Passing drill", 6, 10, 1, 3, 2);
        SessionRequirements session = new SessionRequirements(8, 2, 2);
        assertTrue(drill.isCompatible(session));
    }

    @Test
    void rejectsSessionWithTooFewMiniGoals(){
        Drill drill = new Drill("Passing drill", 6, 10, 1, 3, 2);
        SessionRequirements session = new SessionRequirements(8, 2, 1);
        assertFalse(drill.isCompatible(session));
    }

    @Test
    void startsWithEmptyInstructions(){
        Drill first = new Drill("Test 1", 6, 10, 1, 3, 2); // first constructor
        Drill second = new Drill("Test 2"); // second constructor
        assertEquals("", first.getInstructions());
        assertEquals("", second.getInstructions());
    }

    @Test
    void updatesInstructions(){
        Drill test = new Drill("Test 1");
        test.setInstructions("Instructions");
        assertEquals("Instructions", test.getInstructions());
        test.setInstructions("New Instructions");
        assertEquals("New Instructions", test.getInstructions());
    }

    @Test
    void allowsClearingInstructions() {
        Drill test = new Drill("Test 1");
        test.setInstructions("Instructions");
        test.setInstructions("");
        assertEquals("", test.getInstructions());

    }

    @Test
    void rejectsNullInstructionsWithoutChangingExistingText() {
        Drill test = new Drill("Test 1");
        test.setInstructions("Instructions");
        assertThrows(IllegalArgumentException.class, () -> {
            test.setInstructions(null);
        });
        assertEquals("Instructions", test.getInstructions());
    }

    @Test
    void allowsSessionWhenPlayerRequirementsAreUnspecified() {
        Drill drill = new Drill("Passing drill"); // Create a drill without specifying player requirements.
        SessionRequirements session = new SessionRequirements(8, 2, 2);
        assertTrue(drill.isCompatible(session));
    }

    @Test
    void assignsDifferentIdsToDifferentDrills() {
        Drill first = new Drill("Test 1");
        Drill second = new Drill("Test 1");
        assertNotEquals(first.getId(), second.getId());
    }

    @Test
    void copyHasDifferentId() {
        Drill original = new Drill("Test 1");
        Drill copy = original.copyForAdaptation();
        assertNotEquals(original.getId(), copy.getId());
    }

    @Test
    void copyReferencesSourceDrillId() {
        Drill original = new Drill("Test 1");
        Drill copy = original.copyForAdaptation();
        assertEquals(original.getId(), copy.getSourceDrillId());
    }

    @Test
    void copyPreservesUnspecifiedPlayerRequirements() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 2, 3);
        Drill originalWithoutPlayerRequirements = new Drill("Drill without player requirements");
        Drill copyWithoutPlayerRequirements = originalWithoutPlayerRequirements.copyForAdaptation();        
        assertTrue(copyWithoutPlayerRequirements.isCompatible(sessionRequirements));
        assertEquals(originalWithoutPlayerRequirements.getName(), copyWithoutPlayerRequirements.getName());
        assertEquals(originalWithoutPlayerRequirements.getInstructions(), copyWithoutPlayerRequirements.getInstructions());
    }

    @Test
    void copyPreservesSpecifiedPlayerRequirements() {
        SessionRequirements suitableSessionRequirements = new SessionRequirements(12, 2, 3);
        SessionRequirements unsuitableSessionRequirementsWithTooFewGoalkeepers = new SessionRequirements(12, 1, 3);
        SessionRequirements unsuitableSessionRequirementsWithTooLittleEquipment = new SessionRequirements(12, 2, 1);
        Drill originalWithPlayerRequirements = new Drill("Drill with suitable player requirements", 8, 12, 2, 4, 2);
        Drill copyWithPlayerRequirements = originalWithPlayerRequirements.copyForAdaptation();
        assertTrue(copyWithPlayerRequirements.isCompatible(suitableSessionRequirements));
        assertFalse(copyWithPlayerRequirements.isCompatible(unsuitableSessionRequirementsWithTooFewGoalkeepers));
        assertFalse(copyWithPlayerRequirements.isCompatible(unsuitableSessionRequirementsWithTooLittleEquipment));
    }

    @Test
    void editingCopyDoesNotChangeOriginal() {
        Drill original = new Drill("Drill without player requirements", 8, 12, 2, 4, 2);
        original.setInstructions("Original");
        Drill copy = original.copyForAdaptation();
        copy.setInstructions("Copy");
        assertEquals("Original", original.getInstructions());
        assertEquals("Copy", copy.getInstructions());
    }

    @Test
    void copyPreservesDrillContent() {
        Drill original = new Drill("Original", 8, 12, 2, 4, 2);
        original.setInstructions("Original");
        Drill copy = original.copyForAdaptation();
        assertEquals("Original", copy.getName());
        assertEquals("Original", copy.getInstructions());
    }
}
