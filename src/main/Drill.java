package main;
public class Drill {
    private String name;

    // Players
    private int minOutfieldPlayers;
    private int maxOutfieldPlayers;
    private int minGoalkeepers;
    private Integer maxGoalkeepers;

    // Equipment
    private int requiredMiniGoals; // 0 for an exercise that needs none

    // Other details
    private int defaultDurationMinutes;
    private String focusTags;
    private String suitablePhases;
    private String instructions;

    //Constructor
    public Drill (String name, int minOutfieldPlayers, int maxOutfieldPlayers, int minGoalkeepers, Integer maxGoalkeepers, int requiredMiniGoals) {
        this.name = name;
        this.minOutfieldPlayers = minOutfieldPlayers;
        this.maxOutfieldPlayers = maxOutfieldPlayers;
        this.minGoalkeepers = minGoalkeepers;
        this.maxGoalkeepers = maxGoalkeepers;
        this.requiredMiniGoals = requiredMiniGoals;
    }

    public boolean isCompatible (SessionRequirements sessionRequirements){
        if (sessionRequirements.getAvailableMiniGoals() < requiredMiniGoals) {
            return false;
        } else if (maxGoalkeepers == null) {
            return (minOutfieldPlayers <= sessionRequirements.getOutfieldPlayers()) && (sessionRequirements.getOutfieldPlayers() <= maxOutfieldPlayers) && 
        (minGoalkeepers <= sessionRequirements.getGoalkeepers());
        } return (minOutfieldPlayers <= sessionRequirements.getOutfieldPlayers()) && (sessionRequirements.getOutfieldPlayers() <= maxOutfieldPlayers) && 
        (minGoalkeepers <= sessionRequirements.getGoalkeepers()) && (sessionRequirements.getGoalkeepers() <= maxGoalkeepers);
    }

    public String getName() {
        return name;
    }

}