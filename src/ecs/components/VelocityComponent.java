package ecs.components;

import ecs.Component;
import math.Vector2D;

/** Velocita' in px/s. */
public class VelocityComponent implements Component {

    public final Vector2D vVelocity;

    public VelocityComponent(double fVx, double fVy) {
        this.vVelocity = new Vector2D(fVx, fVy);
    }
}
