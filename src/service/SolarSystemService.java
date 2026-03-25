package service;

import domain.Planet;
import domain.Position;
import repository.PlanetRepository;
import java.util.*;

/**
 * Service class for all solar system calculations and business logic.
 */
public class SolarSystemService {
    public static final double G = 6.67e-11; // m^3 kg^-1 s^-2
    public static final double EARTH_MASS = 5.972e24; // kg
    public static final double AU_IN_KM = 149597870.7;
    public static final double ACCELERATION = 40.0; // m/s^2 (4 engines * 10 m/s^2)

    private final PlanetRepository planetRepository;
    private Map<String, Planet> planetMap;

    public SolarSystemService() {
        this.planetRepository = new PlanetRepository();
        this.planetMap = planetRepository.loadPlanets();
    }


    public Map<String, Planet> getPlanetMap() {
        return planetMap;
    }

    public Map<String, Double> getEscapeVelocities() {
        Map<String, Double> result = new LinkedHashMap<>();
        for (Planet planet : getPlanetMap().values()) {
            double v = calculateEscapeVelocity(planet);
            result.put(planet.name, v);
        }
        return result;
    }

    public Map<String, Map<String, Double>> getRocketTimesAndDistances() {
        Map<String, Map<String, Double>> result = new LinkedHashMap<>();
        for (Planet planet : getPlanetMap().values()) {
            double v = calculateEscapeVelocity(planet);
            double t = v / ACCELERATION;
            double d = 0.5 * ACCELERATION * t * t;
            Map<String, Double> values = new HashMap<>();
            values.put("time", t);
            values.put("distance", d);
            result.put(planet.name, values);
        }
        return result;
    }

    public Map<String, Object> computeJourney(Planet start, Planet dest) {
        double distanceAU = Math.abs(start.orbitalRadius - dest.orbitalRadius);
        double distanceKm = distanceAU * AU_IN_KM;
        return computeJourneyAux(start, dest, distanceKm);
    }

    public Map<String, Double> getPlanetAngles(double days) {
        Map<String, Position> positions = getPlanetPositions(planetMap, days);
        Map<String, Planet> planetMap = getPlanetMap();
        Map<String, Double> angles = new LinkedHashMap<>();
        for (Planet planet : planetMap.values()) {
            Position pos = positions.get(planet.name.toLowerCase());
            if (pos != null && planet.orbitalRadius > 0 && planet.orbitalPeriod > 0) {
                double angle = Math.atan2(pos.y, pos.x) * 180.0 / Math.PI;
                if (angle < 0) angle += 360.0;
                angles.put(planet.name, angle);
            }
        }
        return angles;
    }

    public Map<String, Object> findOptimalTransferWindow(
            Map<String, Planet> planetMap,
            String startName,
            String destName,
            int startDay,
            int maxWaitDays
    ) {
        double minDistance = Double.MAX_VALUE;
        int bestDay = -1;
        Map<String, Position> bestPositions = null;

        for (int day = 0; day <= maxWaitDays; day++) {
            double currentDay = startDay + day;
            Map<String, Position> positions = getPlanetPositions(planetMap, currentDay);
            Position posStart = positions.get(startName);
            Position posDest = positions.get(destName);
            if (posStart == null || posDest == null) continue;
            double distance = distance(posStart, posDest);

            if (!pathHasCollision(planetMap, positions, startName, destName)) {
                if (distance < minDistance) {
                    minDistance = distance;
                    bestDay = (int) currentDay;
                    bestPositions = positions;
                }
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("bestDay", bestDay);
        result.put("minDistance", minDistance);
        result.put("bestPositions", bestPositions);
        return result;
    }

    public Map<String, Object> findDynamicOptimalTransferWindow(
            Map<String, Planet> planetMap,
            String startName,
            String destName,
            int startDay,
            int maxWaitDays,
            double timeStepSeconds // e.g., 3600 for 1 hour
    ) {
        double minDistance = Double.MAX_VALUE;
        int bestDay = -1;
        Map<String, Position> bestPositions = null;
        Map<String, Object> bestJourney = null;

        for (int day = 0; day <= maxWaitDays; day++) {
            double launchDay = startDay + day;
            Map<String, Position> positionsAtLaunch = getPlanetPositions(planetMap, launchDay);
            Position posStart = positionsAtLaunch.get(startName);
            Position posDest = positionsAtLaunch.get(destName);
            if (posStart == null || posDest == null) continue;

            double distanceAU = distance(posStart, posDest);
            double distanceKm = distanceAU * AU_IN_KM;

            Planet start = planetMap.get(startName);
            Planet dest = planetMap.get(destName);

            double v_esc_start = calculateEscapeVelocity(start);
            double v_esc_dest = calculateEscapeVelocity(dest);
            double v_cruise = Math.max(v_esc_start, v_esc_dest);

            double t_burn = v_cruise / ACCELERATION;
            double d_burn = 0.5 * ACCELERATION * t_burn * t_burn;
            double r_start = (start.diameter * 1000) / 2.0;
            double r_dest = (dest.diameter * 1000) / 2.0;
            double d_cruise = distanceKm * 1000 - d_burn - d_burn - r_start - r_dest;
            double t_cruise = d_cruise / v_cruise;
            double t_total = t_burn + t_cruise + t_burn;

            boolean collision = false;
            int steps = (int) Math.ceil(t_total / timeStepSeconds);

            for (int step = 0; step <= steps; step++) {
                double t = step * timeStepSeconds;
                double currentDay = launchDay + t / 86400.0; // seconds to days
                Map<String, Position> planetPositions = getPlanetPositions(planetMap, currentDay);
                Position rocketPos = getRocketPositionAtTime(posStart, posDest, t, t_burn, t_cruise, t_total);

                for (Planet planet : planetMap.values()) {
                    String pname = planet.name.toLowerCase();
                    if (pname.equals(startName) || pname.equals(destName)) continue;
                    Position planetPos = planetPositions.get(pname);
                    if (planetPos == null) continue;
                    double radiusAU = (planet.diameter * 1000.0 / 2.0) / AU_IN_KM;
                    if (distance(rocketPos, planetPos) < radiusAU) {
                        collision = true;
                        break;
                    }
                }
                if (collision) break;
            }

            if (!collision && distanceAU < minDistance) {
                minDistance = distanceAU;
                bestDay = (int) launchDay;
                bestPositions = positionsAtLaunch;
                bestJourney = computeJourneyAux(start, dest, distanceKm); // reuse your journey method
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("bestDay", bestDay);
        result.put("minDistance", minDistance);
        result.put("bestPositions", bestPositions);
        result.put("bestJourney", bestJourney);
        return result;
    }



    // AUX METHODS

    public Map<String, Object> computeJourneyAux(Planet start, Planet dest, double distanceKm) {
        double v_esc_start = calculateEscapeVelocity(start);
        double v_esc_dest = calculateEscapeVelocity(dest);
        double v_cruise = Math.max(v_esc_start, v_esc_dest); // m/s

        double t_burn = v_cruise / ACCELERATION; // s
        double d_burn = 0.5 * ACCELERATION * t_burn * t_burn; // m

        double r_start = (start.diameter * 1000) / 2.0;
        double r_dest = (dest.diameter * 1000) / 2.0;

        double d_cruise = distanceKm * 1000 - d_burn - d_burn - r_start - r_dest;
        double t_cruise = d_cruise / v_cruise;
        double t_total = t_burn + t_cruise + t_burn;

        Map<String, Object> result = new HashMap<>();
        result.put("t_burn", t_burn);
        result.put("d_burn", d_burn / 1000.0); // km
        result.put("t_cruise", t_cruise);
        result.put("d_cruise", d_cruise / 1000.0); // km
        result.put("t_total", t_total);
        result.put("v_cruise", v_cruise);
        return result;
    }

    private Map<String, Position> getPlanetPositions(Map<String, Planet> planetMap, double days) {
        Map<String, Position> positions = new HashMap<>();
        for (Planet planet : planetMap.values()) {
            if (planet.orbitalRadius > 0 && planet.orbitalPeriod > 0) {
                double angle = ((days % planet.orbitalPeriod) / planet.orbitalPeriod) * 2 * Math.PI;
                double x = planet.orbitalRadius * Math.cos(angle);
                double y = planet.orbitalRadius * Math.sin(angle);
                positions.put(planet.name.toLowerCase(), new Position(x, y));
            }
        }
        return positions;
    }



    // HELPER METHODS

    /**
     * Formats a duration in seconds as "X days, Y hours, Z minutes, S seconds".
     */
    public String formatDuration(double seconds) {
        int days = (int) (seconds / 86400);
        seconds -= days * 86400;
        int hours = (int) (seconds / 3600);
        seconds -= hours * 3600;
        int minutes = (int) (seconds / 60);
        seconds -= minutes * 60;
        return String.format("%d days, %d hours, %d minutes, %.0f seconds", days, hours, minutes, seconds);
    }


    /**
     * Calculates the escape velocity for a planet in m/s.
     */
    private double calculateEscapeVelocity(Planet planet) {
        double mass = planet.mass * EARTH_MASS;
        double radius = (planet.diameter * 1000) / 2.0;
        return Math.sqrt(2 * G * mass / radius);
    }

    /**
     * Returns the Euclidean distance between two positions (in AU).
     */
    private double distance(Position a, Position b) {
        double dx = a.x - b.x, dy = a.y - b.y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Checks if the straight-line path between start and dest collides with any other planet.
     */
    private boolean pathHasCollision(Map<String, Planet> planetMap, Map<String, Position> positions,
                                    String startName, String destName) {
        Position start = positions.get(startName);
        Position dest = positions.get(destName);
        for (Planet planet : planetMap.values()) {
            String pname = planet.name.toLowerCase();
            if (pname.equals(startName) || pname.equals(destName)) continue;
            Position pos = positions.get(pname);
            if (pos == null) continue;
            double radiusAU = (planet.diameter * 1000.0 / 2.0) / AU_IN_KM;
            double dist = distancePointToSegment(pos, start, dest);
            if (dist < radiusAU) return true;
        }
        return false;
    }

    /**
     * Returns the shortest distance from point c to segment ab (in AU).
     */
    private double distancePointToSegment(Position c, Position a, Position b) {
        double dx = b.x - a.x, dy = b.y - a.y;
        double d2 = dx * dx + dy * dy;
        if (d2 == 0) return distance(c, a);
        double t = ((c.x - a.x) * dx + (c.y - a.y) * dy) / d2;
        t = Math.max(0, Math.min(1, t));
        double px = a.x + t * dx, py = a.y + t * dy;
        return Math.sqrt((c.x - px) * (c.x - px) + (c.y - py) * (c.y - py));
    }

    /**
     * Returns the rocket's position (in AU) at time t (seconds since launch)
     */
    public Position getRocketPositionAtTime(
            Position start, Position dest,
            double t, double t_burn, double t_cruise, double totalTime
    ) {
        double dx = dest.x - start.x;
        double dy = dest.y - start.y;
        double totalDist = Math.sqrt(dx * dx + dy * dy);

        double ux = dx / totalDist;
        double uy = dy / totalDist;

        double s;
        if (t <= t_burn) {
            double s_m = 0.5 * SolarSystemService.ACCELERATION * t * t;
            s = s_m / (SolarSystemService.AU_IN_KM * 1000.0);
        } else if (t <= t_burn + t_cruise) {
            double v_cruise = SolarSystemService.ACCELERATION * t_burn;
            double s_burn = 0.5 * SolarSystemService.ACCELERATION * t_burn * t_burn;
            double s_m = s_burn + v_cruise * (t - t_burn);
            s = s_m / (SolarSystemService.AU_IN_KM * 1000.0);
        } else if (t <= totalTime) {
            double v_cruise = SolarSystemService.ACCELERATION * t_burn;
            double s_burn = 0.5 * SolarSystemService.ACCELERATION * t_burn * t_burn;
            double s_cruise = s_burn + v_cruise * t_cruise;
            double t_decel = t - t_burn - t_cruise;
            double s_m = s_cruise + v_cruise * t_decel - 0.5 * SolarSystemService.ACCELERATION * t_decel * t_decel;
            s = s_m / (SolarSystemService.AU_IN_KM * 1000.0);
        } else {
            s = totalDist;
        }

        s = Math.max(0, Math.min(s, totalDist));
        return new Position(start.x + ux * s, start.y + uy * s);
    }
}
