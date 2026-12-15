package ecs.components;

import ecs.Component;

/** Rimbalzo e attrito sul terreno; nMaxBounces = -1 per rimbalzi infiniti. */
public class BounceComponent implements Component {

    public double fBounciness;
    public double fFriction;
    public int nMaxBounces;
    public int nBounces = 0;

    public BounceComponent(double fBounciness, double fFriction, int nMaxBounces) {
        this.fBounciness = fBounciness;
        this.fFriction = fFriction;
        this.nMaxBounces = nMaxBounces;
    }
}
