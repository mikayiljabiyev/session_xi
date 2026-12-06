package main;
public class SessionRequirements {
    // Players
    private int outfieldPlayers;
    private int goalkeepers;
    
    // Equipment
    private int availableMiniGoals;

    // Other details
    private int availableMinutes;
    private String trainingFocus;

    // Constructor
    public SessionRequirements(int outfieldPlayers, int goalkeepers, int availableMiniGoals) {
        this.outfieldPlayers = outfieldPlayers;
        this.goalkeepers = goalkeepers;
        this.availableMiniGoals = availableMiniGoals;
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
        return availableMiniGoals;
    }
}