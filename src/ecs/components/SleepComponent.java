package ecs.components;

import ecs.Component;

/** Stato di sonno: un corpo fermo a contatto col terreno non viene piu' simulato. */
public class SleepComponent implements Component {

    public boolean bAsleep = false;
    public int nCalmSteps = 0;
    /** Posizione da cui e' partito il conteggio degli step calmi. */
    public double fAnchorX = 0.0;
    public double fAnchorY = 0.0;
    /** A contatto col terreno nell'ultimo step. */
    public boolean bContact = false;
}
