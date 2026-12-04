package main;

import java.util.List;
import java.util.Scanner;
import java.io.IOException;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.print("How many outfield players are available? ");
        int outfieldPlayers = scanner.nextInt();

        System.out.print("How many goalkeepers are available? ");
        int goalkeepers = scanner.nextInt();

        System.out.print("How many mini goals are available? ");
        int availableMiniGoals = scanner.nextInt();

        SessionRequirements session = new SessionRequirements(outfieldPlayers, goalkeepers, availableMiniGoals);
        Drill keeperRotation = new Drill("Keeper rotation", 8, 12, 1, null, 3);
        Drill buildOut = new Drill("Build out against a press", 8, 12, 1, 1, 5);

        buildOut.setInstructions("Maintain intensity");

        PlannedDrill plannedKeeperRotation = new PlannedDrill("Main Part", keeperRotation, 15);

        TrainingPlan trainingPlan = new TrainingPlan(session);
        trainingPlan.setTitle("Thursday training");
        trainingPlan.setObjective("Create passing options when building out under pressure.");

        trainingPlan.addDrill(plannedKeeperRotation);
        PlannedDrill copiedBuildOut = trainingPlan.addDrillCopy(buildOut, "Main Part", 30);

        copiedBuildOut.getDrill().setInstructions("Focus on communication");

        List<PlannedDrill> plannedDrills = trainingPlan.getDrills();

        TrainingPlanStorage storage = new TrainingPlanStorage();

        try {
            storage.save(trainingPlan, Path.of("session-demo.json"));
            System.out.println("Session saved");
        } catch (IOException e) {
            System.out.println("Could not save session");
            e.getMessage();
        }

        System.out.println(trainingPlan.getTitle());
        System.out.println("Objective: " + trainingPlan.getObjective());

        for (int i = 0; i < plannedDrills.size(); i++) {
            System.out.println(plannedDrills.get(i).getPhase() + " - " + plannedDrills.get(i).getDrill().getName() + " - " + plannedDrills.get(i).getDurationMinutes() + " minutes");
        }
        System.out.println("Total planned duration: " + trainingPlan.getTotalDurationMinutes() + " minutes");
    }
}