package ecs.components;

import ecs.Component;

/** Vita residua in secondi: a zero l'entity viene distrutta. */
public class LifetimeComponent implements Component {

    public double fRemaining;

    public LifetimeComponent(double fRemaining) {
        this.fRemaining = fRemaining;
    }
}
