package main;

import java.io.IOException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.nio.file.Path;
import java.nio.file.Files;

public class TrainingPlanStorage {
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public void save(TrainingPlan plan, Path path) throws IOException {
        String json = gson.toJson(plan);
        Files.writeString(path, json);
    }
    
    public TrainingPlan load(Path path) throws IOException {
        String json = Files.readString(path);
        try {
            TrainingPlanData trainingPlanData = gson.fromJson(json, TrainingPlanData.class);
            if (trainingPlanData == null || trainingPlanData.requirements() == null || trainingPlanData.drills() == null) {
                throw new IOException("Saved session is missing required data.");
            }
            SessionRequirements requirements = new SessionRequirements(trainingPlanData.requirements().outfieldPlayers(), trainingPlanData.requirements().goalkeepers(), trainingPlanData.requirements().availableMiniGoals());
            TrainingPlan trainingPlan = new TrainingPlan(requirements);
            trainingPlan.setTitle(trainingPlanData.title());
            trainingPlan.setObjective(trainingPlanData.objective());
            for (int i = 0; i < trainingPlanData.drills().size(); i++) {
                if (trainingPlanData.drills().get(i) == null) {
                    throw new IOException("The training plan contains a null entry or drill.");
                }
                Drill restoredDrill = Drill.restore(trainingPlanData.drills().get(i).drill());
                PlannedDrill restoredPlannedDrill = new PlannedDrill(trainingPlanData.drills().get(i).phase(), restoredDrill, trainingPlanData.drills().get(i).durationMinutes());
                trainingPlan.addDrill(restoredPlannedDrill);
            }   
            return trainingPlan;
        } catch (JsonParseException | IllegalArgumentException e) {
            throw new IOException("Saved session contains invalid data.", e);
        }
    }
}
