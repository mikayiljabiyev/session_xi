public record SessionRequirementsData(
    int outfieldPlayers, int goalkeepers, int availableMiniGoals, int availableMinutes
) {
    public SessionRequirementsData(int outfieldPlayers, int goalkeepers, int availableMiniGoals) {
        this(outfieldPlayers, goalkeepers, availableMiniGoals, 0);
    }
}
