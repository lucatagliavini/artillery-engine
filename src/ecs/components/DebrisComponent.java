package ecs.components;

import ecs.Component;

/** Scheggia di terreno. */
public class DebrisComponent implements Component {

    /** Rotazione (rad/s, oraria a schermo). */
    public double fSpin;

    public DebrisComponent(double fSpin) {
        this.fSpin = fSpin;
    }
}
