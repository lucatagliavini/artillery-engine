package effects;

import effects.ParticleSystem.Kind;
import water.Splashes;
import water.WaterSurface;

import java.util.Random;

/** Particelle di un'esplosione: lampo, alone, fuoco, fumo, scintille e polvere; nel liquido splash e bolle. */
public final class ExplosionEffects {

    /** Raggio del cratere a cui si riferiscono le misure delle particelle (px). */
    private static final double REFERENCE_RADIUS = 40.0;


    private ExplosionEffects() {
    }

    /** @param bDust polvere ai lati, se l'esplosione ha scavato il terreno */
    public static void emit(ParticleSystem p, WaterSurface w, double x, double y, double fRadius, boolean bDust) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(fRadius) || fRadius <= 0) return;
        Random r = p.random();
        if (w.isUnderwater(x, y)) {
            Splashes.splash(w, p, x, 700, 4, fRadius);
            for (int i = 0; i < 20; i++) {
                double a = range(r, 0, 2 * Math.PI), d = Math.sqrt(r.nextDouble()) * fRadius;
                p.emit(Kind.BUBBLE, x + Math.cos(a) * d, y + Math.sin(a) * d, 0, 0, range(r, 1.5, 6));
            }
            return;
        }
        double s = fRadius / REFERENCE_RADIUS;
        // Prima le particelle indispensabili: se il sistema e' quasi pieno si perdono le ultime.
        p.emitEffect(Kind.FLASH, x, y, 0, 0, 2.2 * fRadius, 0.12);
        p.emitEffect(Kind.GLOW, x, y, 0, 0, 5.0 * fRadius, 0.5);
        // Fuoco: pochi sbuffi grandi al centro che durano di piu', molti piccoli verso il bordo che si spengono prima.
        for (int i = 0; i < 5; i++) outward(p, Kind.FIRE, x, y, 0.3 * fRadius, range(r, 20, 80), range(r, 28, 40) * s, range(r, 0.45, 0.8));
        for (int i = 0; i < 14; i++) outward(p, Kind.FIRE, x, y, 0.9 * fRadius, range(r, 60, 200), range(r, 11, 22) * s, range(r, 0.25, 0.6));
        for (int i = 0; i < 11; i++) outward(p, Kind.SMOKE, x, y, 0.8 * fRadius, range(r, 10, 60), range(r, 26, 42) * s, range(r, 1.2, 2.2));
        for (int i = 0; i < 7; i++) outward(p, Kind.HAZE, x, y, 0.6 * fRadius, range(r, 20, 80), range(r, 24, 38) * s, range(r, 1.6, 2.6));
        for (int i = 0; i < 22; i++) outward(p, Kind.SPARK, x, y, 0.2 * fRadius, range(r, 200, 700), range(r, 1.5, 3), range(r, 0.4, 0.9));
        if (!bDust) return;
        for (int i = 0; i < 8; i++) {
            double fSide = i % 2 == 0 ? 1.0 : -1.0;
            p.emitEffect(Kind.DUST, x + fSide * fRadius * range(r, 0.5, 1.0), y - fRadius * range(r, 0, 0.4),
                    fSide * range(r, 40, 130), -range(r, 0, 40), range(r, 18, 32) * s, range(r, 0.9, 1.6));
        }
    }

    /** Particella in un punto casuale entro fSpread dal centro, diretta verso l'esterno. */
    private static void outward(ParticleSystem p, Kind k, double x, double y, double fSpread, double fSpeed, double fRadius, double fLife) {
        double a = range(p.random(), 0, 2 * Math.PI), d = Math.sqrt(p.random().nextDouble()) * fSpread;
        p.emitEffect(k, x + Math.cos(a) * d, y + Math.sin(a) * d, Math.cos(a) * fSpeed, Math.sin(a) * fSpeed, fRadius, fLife);
    }

    private static double range(Random r, double fMin, double fMax) {
        return fMin + r.nextDouble() * (fMax - fMin);
    }
}
