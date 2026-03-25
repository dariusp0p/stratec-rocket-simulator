package ui;

import domain.Planet;
import domain.Position;
import service.SolarSystemService;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;

public class ConsoleUI {
    private final SolarSystemService solarSystemService;

    public ConsoleUI() {
        this.solarSystemService = new SolarSystemService();
    }

    public void start() {
        Scanner scanner = new Scanner(System.in);

        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1":
                    displayEscapeVelocities();
                    break;
                case "2":
                    displayRocketTimesAndDistances();
                    break;
                case "3":
                    handleInterplanetaryJourney(scanner);
                    break;
                case "4":
                    simulatePlanetaryPositions(scanner);
                    break;
                case "5":
                    findOptimalTransferWindow(scanner);
                    break;
                case "6":
                    findDynamicOptimalTransferWindowUI(scanner);
                    break;
                case "7":
                    running = false;
                    System.out.println("Goodbye!");
                    break;
                default:
                    System.out.println("Invalid option. Please try again.");
            }
        }
    }

    private void printMenu() {
        System.out.println("\n--- Solar System Rocket Challenge ---");
        System.out.println("1. Display planetary escape velocities");
        System.out.println("2. Rocket time and distance to escape velocity");
        System.out.println("3. Interplanetary journey parameters");
        System.out.println("4. Simulate planetary positions after N days");
        System.out.println("5. Find optimal transfer window between two planets");
        System.out.println("6. Find dynamic optimal transfer window");
        System.out.println("7. Exit");
        System.out.print("Choose an option: ");
    }


    // Stage I
    private void displayEscapeVelocities() {
        Map<String, Double> velocities = solarSystemService.getEscapeVelocities();
        System.out.println("\nEscape velocities (m/s):");
        for (Map.Entry<String, Double> entry : velocities.entrySet()) {
            System.out.printf("%-10s: %.2f m/s (%.2f km/s)%n", entry.getKey(), entry.getValue(), entry.getValue() / 1000.0);
        }
    }

    // Stage II
    private void displayRocketTimesAndDistances() {
        Map<String, Map<String, Double>> data = solarSystemService.getRocketTimesAndDistances();
        System.out.println("\nTime and distance to reach escape velocity:");
        for (Map.Entry<String, Map<String, Double>> entry : data.entrySet()) {
            String name = entry.getKey();
            double t = entry.getValue().get("time");
            double d = entry.getValue().get("distance");
            System.out.printf("%-10s: time = %.1f s, distance = %.1f m (%.1f km)%n", name, t, d, d / 1000.0);
        }
    }

    // Stage III
    private void handleInterplanetaryJourney(Scanner scanner) {
        System.out.print("Enter starting planet: ");
        String startName = scanner.nextLine().trim().toLowerCase();
        System.out.print("Enter destination planet: ");
        String destName = scanner.nextLine().trim().toLowerCase();

        Map<String, Planet> planetMap = solarSystemService.getPlanetMap();

        Planet start = planetMap.get(startName);
        Planet dest = planetMap.get(destName);

        if (start == null || dest == null) {
            System.out.println("Invalid planet name(s).");
            return;
        }
        if (start.orbitalRadius < 0 || dest.orbitalRadius < 0) {
            System.out.println("Orbital radius data missing for one or both planets.");
            return;
        }

        Map<String, Object> journey = solarSystemService.computeJourney(start, dest);

        System.out.println("\nInterplanetary Journey Parameters:");
        System.out.printf("Burn time (start): %.1f s%n", journey.get("t_burn"));
        System.out.printf("Distance from surface at end of burn (start): %.1f km%n", journey.get("d_burn"));
        System.out.printf("Cruise time: %.1f s (%s)%n", journey.get("t_cruise"),
                solarSystemService.formatDuration((double) journey.get("t_cruise")));
        System.out.printf("Distance from surface to start deceleration (dest): %.1f km%n", journey.get("d_burn"));
        System.out.printf("Burn time (dest): %.1f s%n", journey.get("t_burn"));
        System.out.printf("Total travel time: %.1f s (%s)%n", journey.get("t_total"),
                solarSystemService.formatDuration((double) journey.get("t_total")));
    }

    // Stage IV
    private void simulatePlanetaryPositions(Scanner scanner) {
        System.out.print("Enter number of days since t0: ");
        double days;
        try {
            days = Double.parseDouble(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("Invalid number.");
            return;
        }

        System.out.println("\nPlanetary angular positions after " + days + " days:");

        Map<String, Double> angles = solarSystemService.getPlanetAngles(days);
        Map<String, Planet> planetMap = solarSystemService.getPlanetMap();

        for (Planet planet : planetMap.values()) {
            Double angle = angles.get(planet.name);
            if (angle != null) {
                System.out.printf("%-10s: %.2f degrees%n", planet.name, angle);
            } else {
                System.out.printf("%-10s: Orbital period data missing%n", planet.name);
            }
        }
    }

    // Stage V
    private void findOptimalTransferWindow(Scanner scanner) {
        final int START_DAYS = 36500; // 100 years
        final int MAX_WAIT = 3650;    // 10 years

        System.out.print("Enter starting planet: ");
        String startName = scanner.nextLine().trim().toLowerCase();
        System.out.print("Enter destination planet: ");
        String destName = scanner.nextLine().trim().toLowerCase();

        Map<String, Planet> planetMap = solarSystemService.getPlanetMap();
        Planet start = planetMap.get(startName);
        Planet dest = planetMap.get(destName);

        if (start == null || dest == null) {
            System.out.println("Invalid planet name(s).");
            return;
        }
        if (start.orbitalRadius < 0 || dest.orbitalRadius < 0) {
            System.out.println("Orbital radius data missing for one or both planets.");
            return;
        }

        Map<String, Object> result = solarSystemService.findOptimalTransferWindow(
                planetMap, startName, destName, START_DAYS, MAX_WAIT);

        int bestDay = (int) result.get("bestDay");
        if (bestDay == -1) {
            System.out.println("No optimal transfer window found in the next 10 years.");
            return;
        }
        double minDistance = (double) result.get("minDistance");
        Map<String, Position> bestPositions = (Map<String, Position>) result.get("bestPositions");

        System.out.println("\nFirst optimal transfer window found at t0 + " + bestDay + " days (" + (bestDay / 365.25) + " years):");
        System.out.println("Planetary angular positions at this window:");
        for (Planet planet : planetMap.values()) {
            Position pos = bestPositions.get(planet.name.toLowerCase());
            if (pos != null && planet.orbitalRadius > 0 && planet.orbitalPeriod > 0) {
                double angle = Math.atan2(pos.y, pos.x) * 180.0 / Math.PI;
                if (angle < 0) angle += 360.0;
                System.out.printf("%-10s: %.2f degrees%n", planet.name, angle);
            }
        }

        double d_centers = minDistance * SolarSystemService.AU_IN_KM; // in km
        Map<String, Object> journey = solarSystemService.computeJourneyAux(start, dest, d_centers);

        System.out.println("\nInterplanetary Travel Parameters for this window:");
        System.out.printf("Burn time (start): %.1f s%n", journey.get("t_burn"));
        System.out.printf("Distance from surface at end of burn (start): %.1f km%n", journey.get("d_burn"));
        System.out.printf("Cruise time: %.1f s (%s)%n", journey.get("t_cruise"),
                solarSystemService.formatDuration((double) journey.get("t_cruise")));
        System.out.printf("Distance from surface to start deceleration (dest): %.1f km%n", journey.get("d_burn"));
        System.out.printf("Burn time (dest): %.1f s%n", journey.get("t_burn"));
        System.out.printf("Total travel time: %.1f s (%s)%n", journey.get("t_total"),
                solarSystemService.formatDuration((double) journey.get("t_total")));
    }

    private void findDynamicOptimalTransferWindowUI(Scanner scanner) {
        final int START_DAYS = 36500; // 100 years
        final int MAX_WAIT = 3650;    // 10 years
        final double TIME_STEP = 3600; // 1 hour in seconds

        System.out.print("Enter starting planet: ");
        String startName = scanner.nextLine().trim().toLowerCase();
        System.out.print("Enter destination planet: ");
        String destName = scanner.nextLine().trim().toLowerCase();

        Map<String, Planet> planetMap = solarSystemService.getPlanetMap();
        Map<String, Object> result = solarSystemService.findDynamicOptimalTransferWindow(
                planetMap, startName, destName, START_DAYS, MAX_WAIT, TIME_STEP
        );

        int bestDay = (int) result.get("bestDay");
        if (bestDay == -1) {
            System.out.println("No dynamic optimal transfer window found in the next 10 years.");
            return;
        }
        double minDistance = (double) result.get("minDistance");
        Map<String, Position> bestPositions = (Map<String, Position>) result.get("bestPositions");
        Map<String, Object> journey = (Map<String, Object>) result.get("bestJourney");

        System.out.println("\nFirst dynamic optimal transfer window found at t0 + " + bestDay + " days (" + (bestDay / 365.25) + " years):");
        System.out.println("Planetary angular positions at this window:");
        for (Planet planet : planetMap.values()) {
            Position pos = bestPositions.get(planet.name.toLowerCase());
            if (pos != null && planet.orbitalRadius > 0 && planet.orbitalPeriod > 0) {
                double angle = Math.atan2(pos.y, pos.x) * 180.0 / Math.PI;
                if (angle < 0) angle += 360.0;
                System.out.printf("%-10s: %.2f degrees%n", planet.name, angle);
            }
        }

        System.out.println("\nInterplanetary Travel Parameters for this window:");
        System.out.printf("Burn time (start): %.1f s%n", journey.get("t_burn"));
        System.out.printf("Distance from surface at end of burn (start): %.1f km%n", journey.get("d_burn"));
        System.out.printf("Cruise time: %.1f s (%s)%n", journey.get("t_cruise"),
                solarSystemService.formatDuration((double) journey.get("t_cruise")));
        System.out.printf("Distance from surface to start deceleration (dest): %.1f km%n", journey.get("d_burn"));
        System.out.printf("Burn time (dest): %.1f s%n", journey.get("t_burn"));
        System.out.printf("Total travel time: %.1f s (%s)%n", journey.get("t_total"),
                solarSystemService.formatDuration((double) journey.get("t_total")));
    }
}
