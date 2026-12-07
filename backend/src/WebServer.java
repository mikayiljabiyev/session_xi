import io.javalin.Javalin;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.io.IOException;


public class WebServer {
    public static void main(String[] args) {
        TrainingPlan examplePlan = createExamplePlan();
        Gson gson = new Gson();
        TrainingPlanStorage storage = new TrainingPlanStorage();
        Javalin app = Javalin.create(config -> {
            config.routes.get("/api/health", ctx -> ctx.result("Session XI backend is running."));
            config.routes.get("/api/sessions/example", ctx -> {
                ctx.contentType("application/json"); 
                ctx.result(gson.toJson(examplePlan));
            });
            config.routes.post("/api/sessions", ctx -> {
                try {
                    TrainingPlanData data = gson.fromJson(ctx.body(), TrainingPlanData.class);
                    TrainingPlan plan = storage.fromData(data);
                    storage.save(plan, Path.of("session-demo.json"));
                    ctx.result("Session saved.");
                } catch (JsonParseException | IllegalArgumentException e) {
                    ctx.status(400).result("Invalid session data.");
                } catch (IOException e) {
                    ctx.status(500).result("Could not save session.");
                }
            });
            config.routes.get("/api/sessions/saved", ctx -> {
                try {
                    TrainingPlan trainingPlan = storage.load(Path.of("session-demo.json"));
                    ctx.contentType("application/json");
                    ctx.result(gson.toJson(trainingPlan));
                } catch (NoSuchFileException e) {
                    ctx.status(404).result("No saved session yet.");
                } catch (IOException e) {
                    ctx.status(500).result("Could not load saved session.");                   
                }
            });
        });
        app.start(7070);
    }

    private static TrainingPlan createExamplePlan() {
        SessionRequirements sessionRequirements = new SessionRequirements(12, 2, 3);
        TrainingPlan trainingPlan = new TrainingPlan(sessionRequirements);
        trainingPlan.setTitle("Title");
        trainingPlan.setObjective("Objective");
        Drill drill1 = new Drill("Drill 1");
        Drill drill2 = new Drill("Drill 2");
        drill1.setInstructions("Instructions");
        drill2.setInstructions("Instructions");
        PlannedDrill plannedDrill1 = new PlannedDrill("Phase", drill1, 15);
        PlannedDrill plannedDrill2 = new PlannedDrill("Phase", drill2, 15);
        trainingPlan.addDrill(plannedDrill1);
        trainingPlan.addDrill(plannedDrill2);
        return trainingPlan;
    }
}
