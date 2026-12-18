package ecs.components;

import ecs.Component;

/** Cerchio di collisione contro il terreno (raggio in px). */
public class CircleColliderComponent implements Component {

    public double fRadius;
    /** A contatto col terreno nell'ultimo step simulato. */
    public boolean bContact = false;
    /** Normale del terreno nell'ultimo contatto (verso l'esterno): dice la pendenza su cui poggia. */
    public double fNormalX = 0.0, fNormalY = -1.0;

    public CircleColliderComponent(double fRadius) {
        this.fRadius = fRadius;
    }
}
