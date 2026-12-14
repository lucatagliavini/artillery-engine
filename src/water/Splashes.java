package water;

import core.log.Log;
import core.log.LogCategory;
import effects.ParticleSystem;
import effects.ParticleSystem.Kind;

import java.util.Locale;
import java.util.Random;

/**********************************************************************************************
 * Splash: un corpo che entra in acqua da' un impulso alla superficie (proporzionale a
 * velocita' * sqrt(massa)) e genera gocce e bolle (numero proporzionale a velocita' * massa).
 */
public final class Splashes {

    private Splashes() {
    }

    /**
     * @param fX punto d'ingresso (x di mondo)
     * @param fSpeed velocita' verticale d'ingresso (px/s, > 0)
     * @param fMass massa relativa (granata 1, personaggio 4)
     * @param fRadius raggio del corpo (px)
     */
    public static void splash(WaterSurface w, ParticleSystem p, double fX, double fSpeed, double fMass, double fRadius) {
        if (!Double.isFinite(fSpeed) || fSpeed <= 0 || !Double.isFinite(fX)
                || !Double.isFinite(fMass) || fMass <= 0 || !Double.isFinite(fRadius) || fRadius < 0) {
            return;
        }
        w.impulse(fX, Math.min(900.0, fSpeed * w.settings().splashImpulse() * Math.sqrt(fMass)), 2.5 * fRadius + 10.0);
        Random r = p.random();
        double fSurface = w.surfaceY(fX);
        int nDrops = (int) Math.max(4, Math.min(70, Math.round(fSpeed * fMass / 45.0)));
        for (int i = 0; i < nDrops; i++) {
            double u = r.nextDouble();
            p.emit(Kind.DROP,
                    fX + (r.nextDouble() * 2.0 - 1.0) * fRadius,
                    fSurface - 2.0,
                    (r.nextDouble() - 0.5) * (80.0 + 0.35 * fSpeed),
                    -(0.25 + 0.75 * u) * Math.min(fSpeed, 900.0) * 0.75,
                    1.2 + r.nextDouble() * 2.6);
        }
        int nBubbles = Math.min(25, nDrops / 2);
        for (int i = 0; i < nBubbles; i++) {
            p.emit(Kind.BUBBLE,
                    fX + (r.nextDouble() * 2.0 - 1.0) * fRadius * 1.5,
                    fSurface + 8.0 + r.nextDouble() * 30.0,
                    0, 0, 1.2 + r.nextDouble() * (fMass >= 3 ? 4.8 : 2.3));
        }
        Log.debug(LogCategory.WATER, String.format(Locale.ROOT,
                "Splash in x=%.1f velocita'=%.0f massa=%.1f: %d gocce, %d bolle", fX, fSpeed, fMass, nDrops, nBubbles));
    }
}
