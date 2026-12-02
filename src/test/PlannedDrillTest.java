package test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import org.junit.jupiter.api.Test;

import main.PlannedDrill;
import main.Drill;

public class PlannedDrillTest {
    @Test
    void storePositiveDuration() {
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill plannedDrill = new PlannedDrill("phase", drill, 15);
        assertEquals(15, plannedDrill.getDurationMinutes());
    }

    @Test
    void rejectZeroDuration() {
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        assertThrows(IllegalArgumentException.class, () -> {
            new PlannedDrill("Main part", drill, 0);
        });
    }

    @Test
    void rejectNegativeDuration() {
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        assertThrows(IllegalArgumentException.class, () -> {
            new PlannedDrill("Main part", drill, -5);
        });
    }

    @Test
    void storesDurationSeparatelyForEachEntry() {
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("Main part", drill, 10); // Drill with duration of 10 minutes
        PlannedDrill second = new PlannedDrill("Main part", drill, 15); // Drill with duration of 15 minutes
        assertSame(drill, first.getDrill());
        assertSame(drill, second.getDrill());
        assertEquals(10, first.getDurationMinutes());
        assertEquals(15, second.getDurationMinutes());
    }
}
