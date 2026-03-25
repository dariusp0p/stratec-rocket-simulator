package domain;

public class Planet {
    public String name;
    public double diameter;
    public double mass;
    public double orbitalRadius;
    public double orbitalPeriod;

    public Planet(String name, double diameter, double mass) {
        this.name = name;
        this.diameter = diameter;
        this.mass = mass;
        this.orbitalRadius = -1;
        this.orbitalPeriod = -1;
    }
}
