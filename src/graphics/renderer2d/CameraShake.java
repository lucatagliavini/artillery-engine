package graphics.renderer2d;

import java.util.Random;

/** Tremolio della camera: spostamento casuale, solo in disegno, che si spegne in mezzo secondo. */
public final class CameraShake {

    private static final double DECAY_SECONDS = 0.5;

    private final double fMaxOffset;
    private final Random mRandom;
    private double fStrength = 0.0;
    private double fOffsetX = 0.0;
    private double fOffsetY = 0.0;


    /** @param fMaxOffset spostamento massimo in px; 0 = spento */
    public CameraShake(double fMaxOffset, Random mRandom) {
        this.fMaxOffset = fMaxOffset;
        this.mRandom = mRandom;
    }

    /** Aggiunge una scossa di forza 0-1; la somma non supera 1. */
    public void add(double fAdded) {
        if (fAdded > 0.0) this.fStrength = Math.min(1.0, this.fStrength + fAdded);
    }

    public void update(double fDt) {
        this.fStrength = Math.max(0.0, this.fStrength - fDt / DECAY_SECONDS);
        double fReach = this.fMaxOffset * this.fStrength * this.fStrength;
        this.fOffsetX = fReach == 0.0 ? 0.0 : fReach * (this.mRandom.nextDouble() * 2.0 - 1.0);
        this.fOffsetY = fReach == 0.0 ? 0.0 : fReach * (this.mRandom.nextDouble() * 2.0 - 1.0);
    }

    public double offsetX() {
        return this.fOffsetX;
    }

    public double offsetY() {
        return this.fOffsetY;
    }
}
