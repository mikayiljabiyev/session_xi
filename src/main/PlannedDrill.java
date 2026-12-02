package main;

public class PlannedDrill {
    private String phase;
    private Drill drill;
    private int durationMinutes;

    public PlannedDrill(String phase, Drill drill, int durationMinutes) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("The training duration cannot be less than or equal to zero.");
        }
        this.phase = phase;
        this.drill = drill;
        this.durationMinutes = durationMinutes;
    }

    public String getPhase(){
        return phase;
    }

    public Drill getDrill(){
        return drill;
    }

    public int getDurationMinutes(){
        return durationMinutes;
    }

    public void setDurationMinutes(int newDurationMinutes) {
        if (newDurationMinutes <= 0) {
            throw new IllegalArgumentException("Duration must be greater than zero.");
        }
        durationMinutes = newDurationMinutes;
    }
}
