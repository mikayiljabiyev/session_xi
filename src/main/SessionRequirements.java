package main;
public class SessionRequirements {
    // Players
    private int outfieldPlayers;
    private int goalkeepers;
    
    // Equipment
    private int availableEquipment;

    // Other details
    private int availableMinutes;
    private String trainingFocus;

    // Constructor
    public SessionRequirements(int outfieldPlayers, int goalkeepers, int availableMiniGoals) {
        this.outfieldPlayers = outfieldPlayers;
        this.goalkeepers = goalkeepers;
        this.availableEquipment = availableMiniGoals;
    }

    // Getters
    public int getTotalPlayers() {
        return outfieldPlayers + goalkeepers;
    }

    public int getOutfieldPlayers() {
        return outfieldPlayers;
    }

    public int getGoalkeepers() {
        return goalkeepers;
    }

    public int getAvailableMiniGoals() {
        return availableEquipment;
    }
}