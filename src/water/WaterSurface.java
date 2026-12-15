package water;

import core.config.WaterSettings;
import core.log.Log;
import core.log.LogCategory;

import java.util.Locale;

/**********************************************************************************************
 * Superficie dell'acqua come catena di molle (design sez. 5.11).
 * Una colonna ogni columnSpacing px; h = spostamento (positivo verso il basso), v = velocita'.
 *   a = c^2 (h[i-1] + h[i+1] - 2 h[i]) / dx^2 - k h[i] - d v[i]
 * integrata con Eulero semi-implicito e smorzamento implicito
 *   v = (v + (c^2 lap / dx^2 - k h) dt) / (1 + d dt),  h += v dt
 * (stabile per qualunque d >= 0), estremi a derivata nulla, valori limitati.
 * Stabilita' della parte elastica: dt^2 (4 c^2 / dx^2 + k) <= 0.9 * 4; se la config la viola
 * vengono ridotti k e poi c, con WARN.
 * Alle molle si sommano in lettura 3 sinusoidi lente (onde di sottofondo) modulate dal vento.
 */
public final class WaterSurface {

    private static final double MAX_VELOCITY = 2000.0;

    private final WaterSettings mSettings;
    private final double fWidth;
    private final double fSpacing;
    private final double fWaveSpeed;
    private final double fStiffness;
    private final double[] mH;
    private final double[] mV;
    private final double[] mLap;
    private double fRestY;
    /** Tempo delle onde di sottofondo: scorre piano nei liquidi densi. */
    private double fTime = 0.0;
    private double fWind = 0.0;


    public WaterSurface(double fWorldWidth, double fRestY, WaterSettings mSettings, double fFixedDt) {
        this.mSettings = mSettings;
        this.fWidth = fWorldWidth;
        this.fSpacing = mSettings.columnSpacing();
        this.fRestY = fRestY;
        int nColumns = (int) Math.floor(fWorldWidth / this.fSpacing) + 1;
        this.mH = new double[nColumns];
        this.mV = new double[nColumns];
        this.mLap = new double[nColumns];
        // Stabilita': dt^2 (4 c^2 / dx^2 + k) <= BUDGET.
        final double BUDGET = 0.9 * 4.0;
        double fDt2 = fFixedDt * fFixedDt;
        double fK = mSettings.stiffness();
        if (fK * fDt2 > 0.5 * BUDGET) {
            fK = 0.5 * BUDGET / fDt2;
            Log.warn(LogCategory.WATER, String.format(Locale.ROOT,
                    "water.stiffness=%.2f instabile con passo %.5f s: uso %.2f", mSettings.stiffness(), fFixedDt, fK));
        }
        double fMaxC = Math.sqrt((BUDGET / fDt2 - fK) * this.fSpacing * this.fSpacing / 4.0);
        double fC = mSettings.waveSpeed();
        if (fC > fMaxC) {
            Log.warn(LogCategory.WATER, String.format(Locale.ROOT,
                    "water.waveSpeed=%.1f instabile con passo %.5f s e spacing %.1f: uso %.1f",
                    fC, fFixedDt, this.fSpacing, fMaxC));
            fC = fMaxC;
        }
        this.fStiffness = fK;
        this.fWaveSpeed = fC;
        Log.info(LogCategory.WATER, String.format(Locale.ROOT,
                "Acqua: %d colonne, livello y=%.1f, k=%.2f d=%.2f c=%.1f",
                nColumns, fRestY, this.fStiffness, mSettings.damping(), this.fWaveSpeed));
    }

    /** Avanza la simulazione delle molle e il tempo delle onde di sottofondo. */
    public void step(double fDt) {
        int n = this.mH.length;
        double fC2 = this.fWaveSpeed * this.fWaveSpeed / (this.fSpacing * this.fSpacing);
        double k = this.fStiffness, d = this.mSettings.damping();
        double fDampingDivisor = 1.0 + d * fDt;
        double fMaxH = this.mSettings.maxDisplacement();
        for (int i = 0; i < n; i++) {
            double fLeft = this.mH[i > 0 ? i - 1 : i];
            double fRight = this.mH[i < n - 1 ? i + 1 : i];
            this.mLap[i] = fLeft + fRight - 2.0 * this.mH[i];
        }
        for (int i = 0; i < n; i++) {
            double a = fC2 * this.mLap[i] - k * this.mH[i];
            this.mV[i] = clamp((this.mV[i] + a * fDt) / fDampingDivisor, MAX_VELOCITY);
            this.mH[i] = clamp(this.mH[i] + this.mV[i] * fDt, fMaxH);
        }
        this.fTime += fDt * this.mSettings.ambientSpeed();
    }

    public void setWind(double fWind) {
        this.fWind = Double.isFinite(fWind) ? Math.max(-1.0, Math.min(1.0, fWind)) : 0.0;
    }

    public double wind() {
        return this.fWind;
    }

    /** Spostamento delle molle in x (interpolato, x limitato alla mappa). */
    public double springOffset(double fX) {
        if (!Double.isFinite(fX)) return 0.0;
        double f = Math.max(0.0, Math.min(this.mH.length - 1.0, fX / this.fSpacing));
        int i = Math.min(this.mH.length - 2, (int) Math.floor(f));
        if (i < 0) return this.mH[0];
        double a = f - i;
        return this.mH[i] * (1.0 - a) + this.mH[i + 1] * a;
    }

    public double ambientOffset(double fX) {
        return this.ambientOffset(fX, 0.0);
    }

    /** Onde di sottofondo; phase sfasa lo strato posteriore. */
    public double ambientOffset(double fX, double fPhase) {
        double fDir = this.fWind < 0 ? -1.0 : 1.0;
        double fA = this.mSettings.ambientAmplitude() * (1.0 + Math.abs(this.fWind) * this.mSettings.windAmplitudeFactor());
        double t = this.fTime;
        return fA * (0.8 * Math.sin(0.0045 * fX + fDir * 0.6 * t + fPhase)
                + 0.6 * Math.sin(0.012 * fX + fDir * 1.3 * t + fPhase * 1.7)
                + 0.25 * Math.sin(0.031 * fX - fDir * 1.5 * t + fPhase * 0.5));
    }

    /** Quota della superficie in x: riposo + molle + sottofondo. */
    public double surfaceY(double fX) {
        return this.fRestY + this.springOffset(fX) + this.ambientOffset(fX);
    }

    public boolean isUnderwater(double fX, double fY) {
        return fY > this.surfaceY(fX);
    }

    /** Aggiunge velocita' dv alle colonne entro radius da x, con profilo a coseno. */
    public void impulse(double fX, double fDv, double fRadius) {
        if (!Double.isFinite(fX) || !Double.isFinite(fDv) || !Double.isFinite(fRadius) || fRadius <= 0) return;
        int i0 = Math.max(0, (int) Math.floor((fX - fRadius) / this.fSpacing));
        int i1 = Math.min(this.mH.length - 1, (int) Math.ceil((fX + fRadius) / this.fSpacing));
        for (int i = i0; i <= i1; i++) {
            double u = Math.abs(i * this.fSpacing - fX) / fRadius;
            if (u < 1.0) this.mV[i] = clamp(this.mV[i] + fDv * (0.5 + 0.5 * Math.cos(Math.PI * u)), MAX_VELOCITY);
        }
    }

    /** Energia delle molle: cinetica + elastica verso il riposo + tensione tra colonne. */
    public double energy() {
        double fC2 = this.fWaveSpeed * this.fWaveSpeed / (this.fSpacing * this.fSpacing);
        double fE = 0.0;
        for (int i = 0; i < this.mH.length; i++) {
            fE += 0.5 * this.mV[i] * this.mV[i] + 0.5 * this.fStiffness * this.mH[i] * this.mH[i];
            if (i + 1 < this.mH.length) {
                double fDh = this.mH[i + 1] - this.mH[i];
                fE += 0.5 * fC2 * fDh * fDh;
            }
        }
        return fE;
    }

    public double restY() {
        return this.fRestY;
    }

    public void setRestY(double fRestY) {
        this.fRestY = fRestY;
    }

    public int columnCount() {
        return this.mH.length;
    }

    public double columnSpacing() {
        return this.fSpacing;
    }

    public double width() {
        return this.fWidth;
    }

    public WaterSettings settings() {
        return this.mSettings;
    }

    private static double clamp(double fValue, double fMax) {
        return Math.max(-fMax, Math.min(fMax, fValue));
    }
}
