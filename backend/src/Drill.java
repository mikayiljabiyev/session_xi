import java.util.UUID;

public class Drill {
    private final UUID id;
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

    // Diagram
    private DiagramData diagram = null; // null if no diagram

    //Constructor
    public Drill (String name, int minOutfieldPlayers, int maxOutfieldPlayers, int minGoalkeepers, Integer maxGoalkeepers, int requiredMiniGoals) {
        UUID id = UUID.randomUUID();
        this(id, name);
        this.minOutfieldPlayers = minOutfieldPlayers;
        this.maxOutfieldPlayers = maxOutfieldPlayers;
        this.minGoalkeepers = minGoalkeepers;
        this.maxGoalkeepers = maxGoalkeepers;
        this.requiredMiniGoals = requiredMiniGoals;
        this.hasPlayerRequirements = true;
    }

    public Drill (String name) {
        UUID id = UUID.randomUUID();
        this(id, name);
        this.hasPlayerRequirements = false;
    }

    private Drill (UUID id, String name) {
        this.id = id;
        this.name = name;
        this.instructions = "";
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

    public Drill copyForAdaptation () {
        Drill drillCopy;
        if (hasPlayerRequirements) {
            drillCopy = new Drill (name, minOutfieldPlayers, maxOutfieldPlayers, minGoalkeepers, maxGoalkeepers, requiredMiniGoals);
        } else {
            drillCopy = new Drill (name);
        }
        drillCopy.sourceDrillId = id;
        drillCopy.requiredMiniGoals = requiredMiniGoals;
        drillCopy.instructions = instructions;
        drillCopy.defaultDurationMinutes = defaultDurationMinutes;
        drillCopy.focusTags = focusTags;
        drillCopy.suitablePhases = suitablePhases;
        drillCopy.diagram = diagram;
        return drillCopy;
    }

    public static Drill restore(DrillData data) {
        if (data == null || data.id() == null || data.name() == null) {
            throw new IllegalArgumentException();
        }
        Drill restoredDrill = new Drill(data.id(), data.name());
        restoredDrill.setInstructions(data.instructions());
        restoredDrill.sourceDrillId = data.sourceDrillId();
        if (restoredDrill.hasPlayerRequirements = data.hasPlayerRequirements()) {
            restoredDrill.minOutfieldPlayers = data.minOutfieldPlayers();
            restoredDrill.maxOutfieldPlayers = data.maxOutfieldPlayers();
            restoredDrill.minGoalkeepers = data.minGoalkeepers();
            restoredDrill.maxGoalkeepers = data.maxGoalkeepers();
        }
        restoredDrill.requiredMiniGoals = data.requiredMiniGoals();
        restoredDrill.defaultDurationMinutes = data.defaultDurationMinutes();
        restoredDrill.focusTags = data.focusTags();
        restoredDrill.suitablePhases = data.suitablePhases();
        restoredDrill.diagram = data.diagram();
        return restoredDrill;
    }

    // Getters
    public String getName() {
        return name;
    }

    public String getInstructions() {
        return instructions;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSourceDrillId() {
        return sourceDrillId;
    }

    public DiagramData getDiagram() {
        return diagram;
    }

    // Setters
    public void setInstructions(String newInstructions) {
        if (newInstructions == null) {
            throw new IllegalArgumentException("Instructions cannot be null.");
        }
        instructions = newInstructions;
    }
}