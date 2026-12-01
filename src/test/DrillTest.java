package test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
}
