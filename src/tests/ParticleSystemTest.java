package tests;

import core.config.WaterSettings;
import effects.ExplosionEffects;
import effects.ParticleSystem;
import effects.ParticleSystem.Kind;
import terrain.TerrainMask;
import water.Splashes;
import water.WaterSurface;

/** Test headless di gocce, bolle, anelli e splash sull'acqua. */
public class ParticleSystemTest {

    private static final double DT = 1.0 / 120.0;
    private static final double G = 900.0;

    public static void runAllTests() throws Exception {
        testDropFallsIntoWater();
        testDropDiesOnTerrainWithoutImpulse();
        testBubbleRisesAndPops();
        testBubbleInsideTerrainDiesSilently();
        testCapacity();
        testSplashScalesWithMass();
        testSplashIgnoresBadInput();
        testAmbientBubblesOnlyUnderwater();
        testBubblesOnTopIgnoreTerrain();
        testFillStartsAtSteadyState();
        testFillRespectsTerrainAndCapacity();
        testLavaBubblePopsIntoFlame();
        testLavaBubbleIsSlow();
        testFlameStandsStill();
        testEffectsExpire();
        testSmokeRisesAndFollowsWind();
        testFireRises();
        testExplosionFireIsVaried();
        testSparkDiesOnTerrain();
        testUnderwaterExplosionHasNoFire();
        testEffectsRespectCapacity();
        System.out.println("TUTTI I TEST PARTICLESYSTEM PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static WaterSettings calm() throws Exception {
        return WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\n");
    }

    /** Terreno 1280x720 con DIRT per y >= 650. */
    private static TerrainMask floor() {
        TerrainMask m = new TerrainMask(1280, 720);
        for (int y = 650; y < 720; y++) for (int x = 0; x < 1280; x++) m.set(x, y, TerrainMask.DIRT);
        m.consumeDirtyRect();
        return m;
    }

    private static void run(double fSeconds, WaterSurface w, ParticleSystem p, TerrainMask m, Runnable mEachStep) {
        for (int i = 0; i < Math.round(fSeconds / DT); i++) {
            w.step(DT);
            p.step(DT, w, m, G);
            if (mEachStep != null) mEachStep.run();
        }
    }

    private static void testEffectsExpire() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        ParticleSystem p = new ParticleSystem(2000, 1);
        ExplosionEffects.emit(p, w, 600, 300, 40, true);
        for (Kind k : new Kind[]{Kind.FIRE, Kind.SMOKE, Kind.HAZE, Kind.DUST, Kind.SPARK, Kind.FLASH, Kind.GLOW}) {
            LogTest.assertTrue(p.count(k) > 0, "presente " + k);
        }
        run(3.0, w, p, floor(), () -> {
            for (int i = 0; i < p.count(); i++) {
                LogTest.assertTrue(p.lifeFraction(i) >= 0 && p.lifeFraction(i) < 1 && p.variant(i) >= 0 && p.variant(i) < 9, "vita e variante valide");
            }
        });
        LogTest.assertEquals(0, p.count(), "tutto svanito dopo 3 s");
    }

    private static void testSmokeRisesAndFollowsWind() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        w.setWind(1.0);
        ParticleSystem p = new ParticleSystem(10, 1);
        p.emitEffect(Kind.SMOKE, 600, 300, 0, 0, 10, 2.0);
        run(1.0, w, p, floor(), null);
        LogTest.assertTrue(p.y(0) < 280, "il fumo sale: y=" + p.y(0));
        LogTest.assertTrue(p.x(0) > 605, "il vento lo sposta: x=" + p.x(0));
        LogTest.assertTrue(Math.abs(p.lifeFraction(0) - 0.5) < 0.01, "meta' vita");
    }

    private static void testFireRises() throws Exception {
        WaterSurface w = new WaterSurface(1280, 700, calm(), DT);
        ParticleSystem p = new ParticleSystem(10, 1);
        p.emitEffect(Kind.FIRE, 600, 300, 0, 0, 20, 1.0);
        run(0.5, w, p, floor(), null);
        LogTest.assertTrue(p.y(0) < 285 && p.y(0) > 250, "il fuoco sale un po': y=" + p.y(0));
    }

    /** Sbuffi grandi e lenti a spegnersi al centro, piccoli e brevi verso il bordo. */
    private static void testExplosionFireIsVaried() throws Exception {
        WaterSurface w = new WaterSurface(1280, 700, calm(), DT);
        ParticleSystem p = new ParticleSystem(4000, 1);
        for (int i = 0; i < 20; i++) ExplosionEffects.emit(p, w, 600, 300, 40, false);
        p.step(DT, w, floor(), G);
        double fMinLife = 9, fMaxLife = 0;
        double[] mDist = {0, 0};
        int[] mCount = {0, 0};
        for (int i = 0; i < p.count(); i++) {
            if (p.kind(i) != Kind.FIRE) continue;
            double fLife = p.life(i) / p.lifeFraction(i);
            fMinLife = Math.min(fMinLife, fLife);
            fMaxLife = Math.max(fMaxLife, fLife);
            int k = p.radius(i) >= 25 ? 0 : 1;
            mDist[k] += Math.hypot(p.x(i) - 600, p.y(i) - 300);
            mCount[k]++;
        }
        LogTest.assertTrue(fMinLife < 0.32 && fMaxLife > 0.7, "durate varie: " + fMinLife + "-" + fMaxLife);
        LogTest.assertTrue(mCount[0] > 0 && mCount[1] > 2 * mCount[0], "pochi grandi, molti piccoli: " + mCount[0] + ", " + mCount[1]);
        LogTest.assertTrue(mDist[0] / mCount[0] < 0.6 * mDist[1] / mCount[1], "i grandi stanno al centro");
    }

    private static void testSparkDiesOnTerrain() throws Exception {
        WaterSurface w = new WaterSurface(1280, 700, calm(), DT);
        ParticleSystem p = new ParticleSystem(10, 1);
        p.emitEffect(Kind.SPARK, 600, 640, 0, 400, 2, 5.0);
        run(0.2, w, p, floor(), null);
        LogTest.assertEquals(0, p.count(), "scintilla spenta sul terreno");
        LogTest.assertEquals(0.0, w.energy(), "nessun impulso all'acqua");
    }

    private static void testUnderwaterExplosionHasNoFire() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        ParticleSystem p = new ParticleSystem(2000, 1);
        ExplosionEffects.emit(p, w, 600, 560, 40, true);
        LogTest.assertEquals(0, p.count(Kind.FIRE) + p.count(Kind.SMOKE) + p.count(Kind.HAZE) + p.count(Kind.SPARK), "niente fuoco sott'acqua");
        LogTest.assertTrue(p.count(Kind.BUBBLE) > 0, "bolle");
        LogTest.assertTrue(w.energy() > 0, "superficie mossa");
    }

    private static void testEffectsRespectCapacity() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        ParticleSystem p = new ParticleSystem(10, 1);
        ExplosionEffects.emit(p, w, 600, 300, 40, true);
        LogTest.assertEquals(10, p.count(), "mai oltre la capacita'");
        run(3.0, w, p, floor(), null);
    }

    private static void testDropFallsIntoWater() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        ParticleSystem p = new ParticleSystem(100, 1);
        p.emit(Kind.DROP, 300, 450, 0, 100, 2);
        run(2.0, w, p, floor(), null);
        LogTest.assertEquals(0, p.count(), "goccia scomparsa in acqua");
        LogTest.assertTrue(w.energy() > 0, "la goccia ha increspato la superficie");
    }

    private static void testDropDiesOnTerrainWithoutImpulse() throws Exception {
        WaterSurface w = new WaterSurface(1280, 700, calm(), DT);
        ParticleSystem p = new ParticleSystem(100, 1);
        p.emit(Kind.DROP, 300, 600, 0, 0, 2);
        run(1.0, w, p, floor(), null);
        LogTest.assertEquals(0, p.count(), "goccia morta sul terreno");
        LogTest.assertTrue(w.energy() == 0.0, "nessun impulso all'acqua");
    }

    private static void testBubbleRisesAndPops() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        ParticleSystem p = new ParticleSystem(100, 1);
        p.emit(Kind.BUBBLE, 640, 600, 0, 0, 3);
        int[] mMaxRings = {0};
        double[] mMinOffset = {0};
        run(3.0, w, p, floor(), () -> {
            mMaxRings[0] = Math.max(mMaxRings[0], p.count(Kind.RING));
            mMinOffset[0] = Math.min(mMinOffset[0], w.springOffset(640));
        });
        LogTest.assertEquals(0, p.count(Kind.BUBBLE), "bolla scoppiata");
        LogTest.assertEquals(1, mMaxRings[0], "un anello in superficie");
        LogTest.assertTrue(mMinOffset[0] < 0, "lo scoppio solleva la superficie");
        LogTest.assertEquals(0, p.count(Kind.RING), "anello svanito");
    }

    private static void testLavaBubblePopsIntoFlame() throws Exception {
        for (String mType : new String[]{"lava", "water", "acid"}) {
            WaterSurface w = new WaterSurface(1280, 500,
                    WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\nwater.type=" + mType + "\n"), DT);
            ParticleSystem p = new ParticleSystem(100, 1);
            p.emit(Kind.BUBBLE, 640, 515, 0, 0, 5);
            int[] mMax = {0};
            run(6.0, w, p, floor(), () -> mMax[0] = Math.max(mMax[0], p.count(Kind.FLAME)));
            LogTest.assertEquals(mType.equals("lava"), mMax[0] > 0, mType + ": fiammella allo scoppio");
            LogTest.assertEquals(0, p.count(), mType + ": tutto svanito");
        }
    }

    private static void testLavaBubbleIsSlow() throws Exception {
        double[] mRise = new double[2];
        for (int i = 0; i < 2; i++) {
            WaterSurface w = new WaterSurface(1280, 300,
                    WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\nwater.type=" + (i == 0 ? "water" : "lava") + "\n"), DT);
            ParticleSystem p = new ParticleSystem(10, 1);
            p.emit(Kind.BUBBLE, 640, 600, 0, 0, 5);
            run(1.0, w, p, floor(), null);
            mRise[i] = 600 - p.y(0);
        }
        LogTest.assertTrue(mRise[1] > 0 && mRise[1] < 0.25 * mRise[0], "lava: salita lenta, " + mRise[1] + " contro " + mRise[0]);
    }

    /** La fiammella resta dritta e ferma alla base, anche col vento. */
    private static void testFlameStandsStill() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        w.setWind(1.0);
        ParticleSystem p = new ParticleSystem(10, 1);
        p.emitEffect(Kind.FLAME, 600, 300, 0, 0, 10, 2.0);
        run(1.0, w, p, floor(), null);
        LogTest.assertEquals(0.0, p.rotation(0), "nessuna rotazione");
        LogTest.assertEquals(600.0, p.x(0), "x ferma");
        LogTest.assertEquals(300.0, p.y(0), "y ferma");
    }

    private static void testCapacity() throws Exception {
        ParticleSystem p = new ParticleSystem(50, 1);
        for (int i = 0; i < 55; i++) p.emit(Kind.DROP, 10, 10, 0, 0, 1);
        LogTest.assertEquals(50, p.count(), "limite di capacita'");
        LogTest.assertEquals(5, p.droppedCount(), "particelle scartate");
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        for (int i = 0; i < 1000; i++) Splashes.splash(w, p, 100 + i, 800, 4, 11);
        LogTest.assertTrue(p.count() <= 50, "mai oltre la capacita'");
    }

    private static void testSplashScalesWithMass() throws Exception {
        WaterSurface wLight = new WaterSurface(1280, 500, calm(), DT), wHeavy = new WaterSurface(1280, 500, calm(), DT);
        ParticleSystem pLight = new ParticleSystem(1000, 5), pHeavy = new ParticleSystem(1000, 5);
        Splashes.splash(wLight, pLight, 640, 600, 1, 6);
        Splashes.splash(wHeavy, pHeavy, 640, 600, 4, 6);
        LogTest.assertTrue(pHeavy.count(Kind.DROP) > pLight.count(Kind.DROP), "piu' gocce con massa maggiore");
        LogTest.assertTrue(wHeavy.energy() > wLight.energy(), "onda piu' forte con massa maggiore");
    }

    private static void testSplashIgnoresBadInput() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, calm(), DT);
        ParticleSystem p = new ParticleSystem(100, 1);
        Splashes.splash(w, p, 640, 0, 1, 6);
        Splashes.splash(w, p, 640, -5, 1, 6);
        Splashes.splash(w, p, 640, Double.NaN, 1, 6);
        LogTest.assertEquals(0, p.count(), "nessuna particella");
        LogTest.assertTrue(w.energy() == 0.0, "nessun impulso");
    }

    private static void testAmbientBubblesOnlyUnderwater() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500, WaterSurfaceTest.settings("water.ambientBubblesPerSecond=50\n"), DT);
        TerrainMask m = new TerrainMask(1280, 720);
        for (int x = 0; x < 1280; x++) {
            for (int y = (x < 640 ? 650 : 300); y < 720; y++) m.set(x, y, TerrainMask.DIRT);
        }
        ParticleSystem p = new ParticleSystem(2000, 1);
        int[] mSeen = {0};
        run(10.0, w, p, m, () -> {
            for (int i = 0; i < p.count(); i++) {
                if (p.kind(i) == Kind.BUBBLE) {
                    mSeen[0]++;
                    LogTest.assertTrue(p.x(i) < 650, "bolla ambientale solo sul fondale sommerso: x=" + p.x(i));
                }
            }
        });
        LogTest.assertTrue(mSeen[0] > 0, "sono nate bolle ambientali");
    }

    /** Con bubblesOnTop le bolle salgono dal fondo mappa davanti alla roccia e scoppiano in superficie. */
    private static void testBubblesOnTopIgnoreTerrain() throws Exception {
        WaterSurface w = new WaterSurface(1280, 500,
                WaterSurfaceTest.settings("water.ambientBubblesPerSecond=50\nwater.bubblesOnTop=true\n"), DT);
        TerrainMask m = new TerrainMask(1280, 720);
        for (int y = 300; y < 720; y++) for (int x = 0; x < 1280; x++) m.set(x, y, TerrainMask.DIRT);
        ParticleSystem p = new ParticleSystem(2000, 1);
        int[] mMax = {0, 0};
        run(8.0, w, p, m, () -> {
            mMax[0] = Math.max(mMax[0], p.count(Kind.BUBBLE));
            mMax[1] = Math.max(mMax[1], p.count(Kind.RING));
        });
        LogTest.assertTrue(mMax[0] > 0, "bolle davanti alla roccia");
        LogTest.assertTrue(mMax[1] > 0, "scoppiano in superficie");
    }

    /** Il liquido appena creato ha gia' bolle a ogni profondita', quante ne avrebbe dopo un po' di gioco. */
    private static void testFillStartsAtSteadyState() throws Exception {
        for (String mType : new String[]{"lava", "acid"}) {
            TerrainMask m = floor();
            WaterSettings ws = WaterSurfaceTest.settings("water.type=" + mType + "\n");
            WaterSurface w = new WaterSurface(1280, 500, ws, DT), wRef = new WaterSurface(1280, 500, ws, DT);
            ParticleSystem p = new ParticleSystem(2000, 1), pRef = new ParticleSystem(2000, 2);
            p.fillAmbientBubbles(w, m);
            int nStart = p.count(Kind.BUBBLE);
            int[] mThirds = new int[3];
            for (int i = 0; i < p.count(); i++) {
                LogTest.assertTrue(p.y(i) - p.radius(i) >= w.surfaceY(p.x(i)) && p.y(i) < 720, mType + ": bolla nel liquido, y=" + p.y(i));
                mThirds[Math.min(2, Math.max(0, (int) ((p.y(i) - 500) / (220 / 3.0))))]++;
            }
            for (int n : mThirds) LogTest.assertTrue(n >= 0.15 * nStart, mType + ": bolle a ogni profondita': " + java.util.Arrays.toString(mThirds));
            // Riferimento: media a regime di un sistema partito vuoto.
            run(40.0, wRef, pRef, m, null);
            double[] mSum = {0, 0};
            run(40.0, wRef, pRef, m, () -> { mSum[0] += pRef.count(Kind.BUBBLE); mSum[1]++; });
            double fSteady = mSum[0] / mSum[1];
            LogTest.assertTrue(Math.abs(nStart - fSteady) < 0.35 * fSteady, mType + ": all'avvio " + nStart + ", a regime " + fSteady);
        }
    }

    private static void testFillRespectsTerrainAndCapacity() throws Exception {
        TerrainMask m = new TerrainMask(1280, 720);
        for (int x = 0; x < 1280; x++) {
            for (int y = (x < 640 ? 650 : 300); y < 720; y++) m.set(x, y, TerrainMask.DIRT);
        }
        WaterSurface w = new WaterSurface(1280, 500, WaterSurfaceTest.settings("water.ambientBubblesPerSecond=50\n"), DT);
        ParticleSystem p = new ParticleSystem(2000, 1);
        p.fillAmbientBubbles(w, m);
        LogTest.assertTrue(p.count() > 0, "bolle gia' presenti nell'acqua");
        for (int i = 0; i < p.count(); i++) {
            LogTest.assertTrue(p.x(i) < 640 && p.y(i) < 650, "mai dentro la roccia: " + p.x(i) + "," + p.y(i));
        }
        ParticleSystem mSmall = new ParticleSystem(5, 1);
        mSmall.fillAmbientBubbles(w, m);
        LogTest.assertEquals(5, mSmall.count(), "si ferma alla capacita'");
        LogTest.assertEquals(0, mSmall.droppedCount(), "nessuno scarto");
        ParticleSystem mNone = new ParticleSystem(100, 1);
        mNone.fillAmbientBubbles(new WaterSurface(1280, 500, calm(), DT), m);
        LogTest.assertEquals(0, mNone.count(), "bolle disattivate");
    }

    /** Una bolla dentro la roccia (anche se "sopra" la superficie) muore senza anello ne' impulso. */
    private static void testBubbleInsideTerrainDiesSilently() throws Exception {
        WaterSurface w = new WaterSurface(1280, 700, calm(), DT);
        ParticleSystem p = new ParticleSystem(100, 1);
        p.emit(Kind.BUBBLE, 640, 680, 0, 0, 3);
        int[] mMaxRings = {0};
        run(0.5, w, p, floor(), () -> mMaxRings[0] = Math.max(mMaxRings[0], p.count(Kind.RING)));
        LogTest.assertEquals(0, p.count(), "bolla eliminata");
        LogTest.assertEquals(0, mMaxRings[0], "nessun anello");
        LogTest.assertTrue(w.energy() == 0.0, "nessun impulso");
    }
}
