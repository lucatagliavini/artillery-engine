package ecs.components;

import ecs.Component;
import math.Vector2D;

public class TransformComponent implements Component {

    public final Vector2D vPosition;
    public double fRotation;
    public double fScale;

    public TransformComponent(Vector2D vPosition, double fRotation, double fScale) {
        this.vPosition = vPosition;
        this.fRotation = fRotation;
        this.fScale = fScale;
    }

    public TransformComponent() {
        this(new Vector2D(0.0, 0.0), 0.0, 1.0);
    }
}
