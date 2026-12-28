package effects;

import effects.ParticleSystem.Kind;
import water.WaterSurface;

import java.util.Random;

/** Particelle di un colpo diretto che centra un personaggio: lampo, scintille verso chi ha sparato, sbuffo nel verso del colpo. */
public final class HitEffects {

    private static final int SPARKS = 10, BUBBLES = 8;
    /** Mezza apertura del ventaglio delle scintille (radianti). */
    private static final double SPARK_SPREAD = Math.toRadians(50);


    private HitEffects() {
    }

    /** @param dirX verso del colpo (unitario), con dirY */
    public static void emit(ParticleSystem p, WaterSurface w, double x, double y, double dirX, double dirY) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(dirX) || !Double.isFinite(dirY)) return;
        Random r = p.random();
        if (w.isUnderwater(x, y)) {
            for (int i = 0; i < BUBBLES; i++) p.emit(Kind.BUBBLE, x + range(r, -8, 8), y + range(r, -8, 8), 0, 0, range(r, 1.5, 4));
            return;
        }
        p.emitEffect(Kind.FLASH, x, y, 0, 0, 16, 0.08);
        p.emitEffect(Kind.GLOW, x, y, 0, 0, 40, 0.2);
        double fBack = Math.atan2(-dirY, -dirX);
        for (int i = 0; i < SPARKS; i++) {
            double a = fBack + range(r, -SPARK_SPREAD, SPARK_SPREAD), v = range(r, 120, 380);
            p.emitEffect(Kind.SPARK, x, y, Math.cos(a) * v, Math.sin(a) * v, range(r, 1.5, 2.5), range(r, 0.2, 0.45));
        }
        int nPuffs = 4 + r.nextInt(2);
        for (int i = 0; i < nPuffs; i++) {
            double v = range(r, 20, 70);
            p.emitEffect(Kind.HAZE, x + range(r, -3, 3), y + range(r, -4, 4), dirX * v, dirY * v, range(r, 7, 12), range(r, 0.35, 0.55));
        }
    }

    private static double range(Random r, double fMin, double fMax) {
        return fMin + r.nextDouble() * (fMax - fMin);
    }
}
