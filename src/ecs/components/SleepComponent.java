package ecs.components;

import ecs.Component;

/** Stato di sonno: un corpo fermo a contatto col terreno non viene piu' simulato. */
public class SleepComponent implements Component {

    public boolean bAsleep = false;
    public int nCalmSteps = 0;
    /** A contatto col terreno nell'ultimo step. */
    public boolean bContact = false;
}
