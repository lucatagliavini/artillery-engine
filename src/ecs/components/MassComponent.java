package ecs.components;

import ecs.Component;

/** Massa relativa (granata 1, personaggio 4, detrito 0.3): spinta delle esplosioni e splash. */
public class MassComponent implements Component {

    public final double fMass;

    public MassComponent(double fMass) {
        if (!Double.isFinite(fMass) || fMass <= 0) throw new IllegalArgumentException("Massa non valida: " + fMass);
        this.fMass = fMass;
    }
}
