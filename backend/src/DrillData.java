import java.util.UUID;


public record DrillData (
    UUID id,
    UUID sourceDrillId,
    String name,
    String instructions,
    String focusTags,
    String suitablePhases,
    int minOutfieldPlayers,
    int maxOutfieldPlayers,
    int minGoalkeepers,
    int requiredMiniGoals,
    int defaultDurationMinutes,
    Integer maxGoalkeepers,
    boolean hasPlayerRequirements,
    DiagramData diagram
) {}
