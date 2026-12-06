package test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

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

    @Test
    void updatesDuration() {
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill plannedDrill = new PlannedDrill("phase", drill, 15);
        plannedDrill.setDurationMinutes(20);
        assertEquals(20, plannedDrill.getDurationMinutes());
    }

    @Test
    void changingDurationDoesNotAffectAnotherEntry() {
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill first = new PlannedDrill("phase", drill, 15);
        PlannedDrill second = new PlannedDrill("phase", drill, 15);
        first.setDurationMinutes(20);
        assertEquals(15, second.getDurationMinutes());
    }

    @Test
    void rejectsZeroDurationWithoutChangingExistingDuration() {
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill test = new PlannedDrill("phase", drill, 15);
        assertThrows(IllegalArgumentException.class, () -> {
            test.setDurationMinutes(0);
        });
        assertEquals(15, test.getDurationMinutes());
    }

    @Test
    void rejectsNegativeDurationWithoutChangingExistingDuration() {
        Drill drill = new Drill("Test drill", 6, 10, 1, 3, 2);
        PlannedDrill test = new PlannedDrill("phase", drill, 15);
        assertThrows(IllegalArgumentException.class, () -> {
            test.setDurationMinutes(-15);
        });
        assertEquals(15, test.getDurationMinutes());
    }
}
