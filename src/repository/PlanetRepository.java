package repository;

import domain.Planet;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class PlanetRepository {
    private static final String PLANETARY_DATA_PATH = "./data/Planetary_Data.txt";
    private static final String SOLAR_SYSTEM_DATA_PATH = "./data/Solar_System_Data.txt";
    private static final double EARTH_MASS = 5.972e24; // kg

    public Map<String, Planet> loadPlanets() {
        Map<String, Planet> planetMap = new HashMap<>();
        loadPlanetaryData(planetMap, PLANETARY_DATA_PATH);
        loadSolarSystemData(planetMap, SOLAR_SYSTEM_DATA_PATH);
        return planetMap;
    }

    private void loadPlanetaryData(Map<String, Planet> planetMap, String filePath) {
        try (BufferedReader reader = Files.newBufferedReader(Paths.get(filePath))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                try {
                    Planet planet = parsePlanetLine(line);
                    planetMap.put(planet.name.toLowerCase(), planet);
                } catch (Exception e) {
                    System.out.println("Error parsing line: " + line + " (" + e.getMessage() + ")");
                }
            }
        } catch (IOException e) {
            System.out.println("Error reading " + filePath + ": " + e.getMessage());
        }
    }

    private void loadSolarSystemData(Map<String, Planet> planetMap, String filePath) {
        try (BufferedReader reader = Files.newBufferedReader(Paths.get(filePath))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int colonIdx = line.indexOf(':');
                if (colonIdx == -1) continue;
                String name = line.substring(0, colonIdx).trim().toLowerCase();
                String[] parts = line.substring(colonIdx + 1).split(",");
                double orbitalRadius = -1, orbitalPeriod = -1;
                for (String part : parts) {
                    part = part.trim();
                    if (part.startsWith("orbital radius")) {
                        String val = part.replaceAll("[^0-9.]", "");
                        orbitalRadius = Double.parseDouble(val);
                    } else if (part.startsWith("period")) {
                        String val = part.replaceAll("[^0-9.]", "");
                        orbitalPeriod = Double.parseDouble(val);
                    }
                }
                Planet planet = planetMap.get(name);
                if (planet != null) {
                    if (orbitalRadius > 0) planet.orbitalRadius = orbitalRadius;
                    if (orbitalPeriod > 0) planet.orbitalPeriod = orbitalPeriod;
                }
            }
        } catch (IOException e) {
            System.out.println("Error reading " + filePath + ": " + e.getMessage());
        }
    }

    Planet parsePlanetLine(String line) {
        int colonIdx = line.indexOf(':');
        if (colonIdx == -1) throw new IllegalArgumentException("No colon found");
        String name = line.substring(0, colonIdx).trim();

        int diamIdx = line.indexOf("diameter =");
        int kmIdx = line.indexOf("km", diamIdx);
        if (diamIdx == -1 || kmIdx == -1) throw new IllegalArgumentException("Diameter info missing");
        String diamStr = line.substring(diamIdx + 10, kmIdx).trim();
        double diameter = Double.parseDouble(diamStr);

        int massIdx = line.indexOf("mass =");
        if (massIdx == -1) throw new IllegalArgumentException("Mass info missing");
        String massPart = line.substring(massIdx + 6).trim();
        double mass;
        if (massPart.endsWith("Earths")) {
            String numStr = massPart.substring(0, massPart.length() - 6).trim();
            double massRelEarth = Double.parseDouble(numStr);
            mass = massRelEarth;
        } else if (massPart.endsWith("kg")) {
            String numStr = massPart.substring(0, massPart.length() - 2).trim();
            numStr = numStr.replace("*", "").replace("^", "E").replace("10E", "E");
            numStr = numStr.replace(" ", "");
            mass = Double.parseDouble(numStr) / EARTH_MASS;
        } else {
            throw new IllegalArgumentException("Unknown mass unit");
        }

        return new Planet(name, diameter, mass);
    }
}
