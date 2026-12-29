import io.javalin.http.BadRequestResponse;
import java.util.*;

final class PlanValidation {
    private static void require(boolean valid, String message) {
        if (!valid) throw new BadRequestResponse(message);
    }

    static void check(TrainingPlanData p) {
        require(p != null && p.title() != null && !p.title().isBlank(), "Give the session a title.");
        require(p.requirements() != null && p.drills() != null && p.objective() != null, "Incomplete session.");
        require(p.title().length()<=160 && p.objective().length()<=4000 && p.drills().size()<=60,
                "Use a title up to 160 characters, an objective up to 4,000 and at most 60 drills.");
        var r = p.requirements();
        require(r.outfieldPlayers() >= 0 && r.goalkeepers() >= 0 && r.availableMiniGoals() >= 0
                && r.availableMinutes() >= 0, "Session limits must be non-negative.");
        Set<UUID> ids = new HashSet<>();
        for (var entry : p.drills()) {
            require(entry != null && entry.drill() != null && entry.durationMinutes() > 0 && entry.durationMinutes() <= 1440, "Check drill durations.");
            var d = entry.drill();
            require(d.id() != null && ids.add(d.id()) && d.name() != null && !d.name().isBlank(),
                    "Each drill needs a name and unique ID.");
            require(d.name().length()<=160 && (d.instructions()==null || d.instructions().length()<=10000)
                    && (entry.phase()==null || entry.phase().length()<=80), "Drill text too long.");
            require(d.requiredMiniGoals() >= 0 && d.minOutfieldPlayers() >= 0 && d.minGoalkeepers() >= 0
                    && (!d.hasPlayerRequirements() || (d.maxOutfieldPlayers() >= d.minOutfieldPlayers()
                    && (d.maxGoalkeepers() == null || d.maxGoalkeepers() >= d.minGoalkeepers()))),
                    "Check player ranges and equipment.");
            if (d.diagram() == null) continue;
            var diagram = d.diagram();
            require(diagram.steps().size() < 20,"Use at most 20 steps per diagram.");
            frame(diagram.layout(),diagram.elements(),diagram.caption());
            for (var step : diagram.steps()) {
                require(step!=null,"Missing step.");
                frame(step.layout(),step.elements(),step.caption());
            }
        }
    }
    private static void frame(String layout,List<DiagramElementData> elements,String caption) {
            require(Arrays.asList("full","half","goal-end").contains(layout), "Unknown pitch layout.");
            require(elements!=null && elements.size()<=200 && (caption==null || caption.length()<=500),
                "Use at most 200 markers and a 500-character caption per step.");
            Set<UUID> markers = new HashSet<>();
            for (var e : elements) {
                require(e!=null && e.id() != null && markers.add(e.id()) && Double.isFinite(e.x()) && Double.isFinite(e.y())
                    && Arrays.asList("player","cone","ball","movement-arrow","passing-arrow","goal","mini-goal","zone","text").contains(e.type())
                    && (e.color() == null || e.color().matches("[a-z]{1,20}")), "Invalid marker.");
                require(e.x()>=0 && e.x()<=100 && e.y()>=0 && e.y()<=60
                    && (e.number()==null || e.number()>=0 && e.number()<=99)
                    && (e.label()==null || e.label().length()<=60)
                    && (!"text".equals(e.type()) || e.label()!=null && !e.label().isBlank()), "Check marker coordinates, label and number.");
                if (e.type().equals("zone") || e.type().endsWith("-arrow"))
                    require(e.dx() != null && e.dy() != null && Double.isFinite(e.dx()) && Double.isFinite(e.dy()) && Math.abs(e.dx())<=100 && Math.abs(e.dy())<=60,
                            "Invalid arrow.");
            }
    }
}
