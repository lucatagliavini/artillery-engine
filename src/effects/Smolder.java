package effects;

import effects.ParticleSystem.Kind;
import terrain.TerrainMask;
import water.WaterSurface;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**********************************************************************************************
 * Braci: pochi punti precisi sul fondo di un cratere che fumano per qualche secondo, con piccole
 * fiamme nella prima meta'. Solo effetto. Si spengono se il terreno che le regge viene scavato o sommerso.
 */
public final class Smolder {

    /** Raggio minimo del cratere per lasciare braci (px). */
    private static final double MIN_RADIUS = 25.0;
    private static final int MAX_POINTS = 24;
    private static final int MAX_TRIES = 12;
    /** Direzioni ammesse dal centro del cratere (90 gradi = in basso) e distanza minima tra due punti. */
    private static final double MIN_ANGLE = Math.toRadians(30);
    private static final double MAX_ANGLE = Math.toRadians(150);
    private static final double MIN_SPREAD = Math.toRadians(25);

    /** Dislivello massimo tra la brace e una sua fiammella (px). */
    private static final int MAX_STEP = 10;

    private static final class Point {
        final int x;
        final int y;
        double fAge = 0.0;
        double fSmoke = 0.0;
        double fFire = 0.0;
        /** Parte da 1: l'alone si vede subito. */
        double fGlow = 1.0;

        Point(int x, int y) {
            this.x = x;
            this.y = y;
        }
    }

    private final int nMaxPerCrater;
    private final double fDuration;
    private final Random mRandom;
    private final List<Point> mPoints = new ArrayList<>();


    public Smolder(int nMaxPerCrater, double fDuration, Random mRandom) {
        this.nMaxPerCrater = nMaxPerCrater;
        this.fDuration = fDuration;
        this.mRandom = mRandom;
    }

    /** Accende le braci di un cratere appena scavato; ritorna quante. */
    public int ignite(TerrainMask m, WaterSurface w, double cx, double cy, double fRadius) {
        if (this.nMaxPerCrater <= 0 || this.fDuration <= 0 || !Double.isFinite(cx) || !Double.isFinite(cy)
                || !Double.isFinite(fRadius) || fRadius < MIN_RADIUS) return 0;
        int nWanted = 1 + this.mRandom.nextInt(this.nMaxPerCrater);
        List<Double> mAngles = new ArrayList<>();
        int nLit = 0;
        for (int i = 0; i < MAX_TRIES && nLit < nWanted; i++) {
            double a = MIN_ANGLE + this.mRandom.nextDouble() * (MAX_ANGLE - MIN_ANGLE);
            if (mAngles.stream().anyMatch(o -> Math.abs(o - a) < MIN_SPREAD)) continue;
            Point p = floorPoint(m, cx, cy, fRadius, a);
            if (p == null || w.isUnderwater(p.x, p.y)) continue;
            mAngles.add(a);
            this.mPoints.add(p);
            nLit++;
        }
        while (this.mPoints.size() > MAX_POINTS) this.mPoints.removeFirst();
        return nLit;
    }

    /** Prima cella DIRT attorno al bordo del cratere nella direzione data; null se non c'e'. */
    private static Point floorPoint(TerrainMask m, double cx, double cy, double fRadius, double fAngle) {
        for (double d = fRadius - 2.0; d <= fRadius + 4.0; d += 0.5) {
            int x = (int) Math.floor(cx + Math.cos(fAngle) * d), y = (int) Math.floor(cy + Math.sin(fAngle) * d);
            if (m.get(x, y) == TerrainMask.DIRT) return new Point(x, y);
        }
        return null;
    }

    public void step(double fDt, ParticleSystem p, TerrainMask m, WaterSurface w) {
        this.mPoints.removeIf(b -> {
            b.fAge += fDt;
            return b.fAge >= this.fDuration || m.get(b.x, b.y) != TerrainMask.DIRT || w.isUnderwater(b.x, b.y);
        });
        Random r = this.mRandom;
        for (Point b : this.mPoints) {
            double k = 1.0 - b.fAge / this.fDuration;
            b.fSmoke += 9.0 * k * fDt;
            for (; b.fSmoke >= 1.0; b.fSmoke--) {
                double x = b.x + r.nextDouble() * 4.0 - 2.0;
                int y = surfaceNear(m, x, b.y);
                p.emitEffect(Kind.WISP, y < 0 ? b.x : x, (y < 0 ? b.y : y) - 1.0, 0, -30, 11.0 + r.nextDouble() * 7.0, 1.4 + r.nextDouble());
            }
            if (k <= 0.5) continue;
            b.fFire += 10.0 * fDt;
            for (; b.fFire >= 1.0; b.fFire--) {
                double x = b.x + r.nextDouble() * 6.0 - 3.0;
                int y = surfaceNear(m, x, b.y);
                p.emitEffect(Kind.FLAME, y < 0 ? b.x : x, y < 0 ? b.y : y, 0, 0, 4.0 + r.nextDouble() * 3.0, 0.25 + r.nextDouble() * 0.15);
            }
            b.fGlow += 5.0 * fDt;
            for (; b.fGlow >= 1.0; b.fGlow--) p.emitEffect(Kind.GLOW, b.x, b.y, 0, 0, 35.0, 0.4);
        }
    }

    /** Superficie (cella piena con il vuoto sopra) nella colonna x entro MAX_STEP da y; -1 se non c'e'. */
    private static int surfaceNear(TerrainMask m, double fX, int y) {
        int x = (int) Math.floor(fX);
        for (int d = 0; d <= MAX_STEP; d++) {
            if (m.isSolid(x, y - d) && !m.isSolid(x, y - d - 1)) return y - d;
            if (m.isSolid(x, y + d) && !m.isSolid(x, y + d - 1)) return y + d;
        }
        return -1;
    }

    /** Punti accesi. */
    public int count() {
        return this.mPoints.size();
    }
}
