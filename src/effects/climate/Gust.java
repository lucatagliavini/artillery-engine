package effects.climate;

import java.util.Random;

/**********************************************************************************************
 * Folate: ogni tanto una fascia di vento piu' forte attraversa lo schermo nel verso del vento. Verso e durata si decidono
 * alla nascita: se il vento cambia, quella in corso finisce com'era cominciata.
 */
public final class Gust {

    /** Con meno vento di cosi' non ne nascono. */
    private static final double MIN_WIND = 0.15;
    /** Tempo per attraversare lo schermo col vento al massimo, e limite col vento debole (s). */
    private static final double CROSSING = 2.5, MAX_CROSSING = 6.0;

    private final ClimateDef.Gusts mSettings;
    private final double fViewW, fHalf;
    private final Random mRandom;
    private boolean bActive = false;
    private double fWait;
    /** Centro della fascia (px virtuali) e velocita' (px/s). */
    private double fCenter, fSpeed;


    public Gust(ClimateDef.Gusts g, double fViewW, Random r) {
        this.mSettings = g;
        this.fViewW = fViewW;
        this.fHalf = g.width() * fViewW / 2;
        this.mRandom = r;
        this.fWait = this.nextWait();
    }

    private double nextWait() {
        return this.mSettings.everyMin() + this.mRandom.nextDouble() * (this.mSettings.everyMax() - this.mSettings.everyMin());
    }

    /** @param fWind vento da -1 a 1 */
    public void step(double fDt, double fWind) {
        if (this.bActive) {
            this.fCenter += this.fSpeed * fDt;
            if (this.fSpeed > 0 ? this.fCenter <= this.fViewW + this.fHalf : this.fCenter >= -this.fHalf) return;
            this.bActive = false;
            this.fWait = this.nextWait();
            return;
        }
        if (Math.abs(fWind) < MIN_WIND) return;
        this.fWait -= fDt;
        if (this.fWait > 0) return;
        this.bActive = true;
        this.fSpeed = Math.signum(fWind) * (this.fViewW + 2 * this.fHalf) / Math.min(MAX_CROSSING, CROSSING / Math.abs(fWind));
        this.fCenter = fWind > 0 ? -this.fHalf : this.fViewW + this.fHalf;
    }

    /** Forza in un punto dello schermo: 1 al centro della fascia, 0 fuori, con bordi morbidi. */
    public double strengthAt(double x) {
        if (!this.bActive) return 0;
        double u = Math.max(0, 1 - Math.abs(x - this.fCenter) / this.fHalf);
        return u * u * (3 - 2 * u);
    }

    public boolean active() {
        return this.bActive;
    }
}
