package ecs.components;

import ecs.Component;

/** Soggetto alla gravita': 1 = normale. */
public class GravityComponent implements Component {

    public double fScale;

    public GravityComponent(double fScale) {
        this.fScale = fScale;
    }
}
