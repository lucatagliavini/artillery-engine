package ecs.components;

import ecs.Component;

/** Cerchio di collisione contro il terreno (raggio in px). */
public class CircleColliderComponent implements Component {

    public double fRadius;

    public CircleColliderComponent(double fRadius) {
        this.fRadius = fRadius;
    }
}
