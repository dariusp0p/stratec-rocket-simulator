package domain;

public class Position {
    public final double x, y;
    public Position(double x, double y) { this.x = x; this.y = y; }
    public double distanceTo(Position other) {
        double dx = x - other.x, dy = y - other.y;
        return Math.sqrt(dx * dx + dy * dy);
    }
}
