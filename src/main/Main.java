package main;
import java.util.List;
import java.util.Scanner;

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
        Drill unlimitedKeepers = new Drill("Keeper rotation", 8, 12, 1, null, 3);
        Drill exactlyOneKeeper = new Drill("Build out against a press", 8, 12, 1, 1, 5);

        TrainingPlan trainingPlan = new TrainingPlan(session);

        trainingPlan.addDrill(exactlyOneKeeper);
        trainingPlan.addDrill(unlimitedKeepers);

        List<Drill> plannedDrills = trainingPlan.getDrills();

        if (plannedDrills.size() == 0) {
            System.out.println("No drills found");
        }
        for (int i = 0; i < plannedDrills.size(); i++) {
            System.out.println(plannedDrills.get(i).getName());
        }
    }
}