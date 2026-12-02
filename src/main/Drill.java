package main;

import java.util.UUID;

public class Drill {
    private final UUID id = UUID.randomUUID();
    private UUID sourceDrillId;
    private String name;

    // Players
    private int minOutfieldPlayers; // if 0, outfield players are optional
    private int maxOutfieldPlayers; // if 0, it is a goalkeeper-specific drill
    private int minGoalkeepers;
    private Integer maxGoalkeepers;
    private boolean hasPlayerRequirements;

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
        this.instructions = "";
        this.hasPlayerRequirements = true;
    }

    public Drill (String name) {
        this.name = name;
        this.instructions = "";
        this.hasPlayerRequirements = false;
    }

    public boolean isCompatible (SessionRequirements sessionRequirements){
        if (sessionRequirements.getAvailableMiniGoals() < requiredMiniGoals) {
            return false;
        } else if (!hasPlayerRequirements) {
            return true;
        } else if (maxGoalkeepers == null) {
            return (minOutfieldPlayers <= sessionRequirements.getOutfieldPlayers()) && (sessionRequirements.getOutfieldPlayers() <= maxOutfieldPlayers) && 
        (minGoalkeepers <= sessionRequirements.getGoalkeepers());
        } return (minOutfieldPlayers <= sessionRequirements.getOutfieldPlayers()) && (sessionRequirements.getOutfieldPlayers() <= maxOutfieldPlayers) && 
        (minGoalkeepers <= sessionRequirements.getGoalkeepers()) && (sessionRequirements.getGoalkeepers() <= maxGoalkeepers);
    }

    public String getName() {
        return name;
    }

    public String getInstructions() {
        return instructions;
    }

    public void setInstructions(String newInstructions) {
        if (newInstructions == null) {
            throw new IllegalArgumentException("Instructions cannot be null.");
        }
        instructions = newInstructions;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSourceDrillId() {
        return sourceDrillId;
    }

    public Drill copyForAdaptation () {
        Drill drillCopy;
        if (hasPlayerRequirements) {
            drillCopy = new Drill (name, minOutfieldPlayers, maxOutfieldPlayers, minGoalkeepers, maxGoalkeepers, requiredMiniGoals);
        } else {
            drillCopy = new Drill (name);
        }
        drillCopy.sourceDrillId = id;
        drillCopy.instructions = instructions;
        drillCopy.defaultDurationMinutes = defaultDurationMinutes;
        drillCopy.focusTags = focusTags;
        drillCopy.suitablePhases = suitablePhases;
        return drillCopy;
    }
}