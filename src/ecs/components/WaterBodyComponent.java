package ecs.components;

import ecs.Component;

/** Corpo che interagisce col liquido: splash all'ingresso, poi affonda. */
public class WaterBodyComponent implements Component {

    public boolean bSubmerged = false;
    public double fTimeUnderwater = 0.0;
    public double fBubbleAccumulator = 0.0;
}
