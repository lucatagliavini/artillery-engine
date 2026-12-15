package ecs.components;

import ecs.Component;

/** Spinto dal vento: 1 = pieno effetto. */
public class WindAffectedComponent implements Component {

    public double fFactor;

    public WindAffectedComponent(double fFactor) {
        this.fFactor = fFactor;
    }
}
