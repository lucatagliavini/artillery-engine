package tests;

import core.config.ConfigLoader;
import core.config.MapSettings;
import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Component;
import ecs.Entity;
import ecs.World;
import ecs.components.BounceComponent;
import ecs.components.CircleColliderComponent;
import ecs.components.GravityComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.MotionSystem;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsQueries;
import ecs.systems.TerrainCollisionSystem;
import math.Vector2D;
import terrain.TerrainGenerator;
import terrain.TerrainMask;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Test headless della collisione corpo-terreno: appoggio, rimbalzi, attrito, muri sottili, casi limite. */
public class TerrainCollisionTest {

    static final double DT = 1.0 / 120.0;
    private static final int W = 400, H = 300, FLOOR = 250;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testFallsAndRestsOnFloor();
        testNoTunnelingThinWall();
        testMaxBouncesRemovesDebris();
        testFrictionSlowsSliding();
        testSlidesAlongFloor();
        testSlideDistanceIndependentOfStep();
        testSlopes();
        testFastBounceKeepsMoving();
        testBordersKeepBodyInside();
        testSpawnInsideSolidGetsOut();
        testNonFiniteBodyRemoved();
        testSubstepCap();
        testFallsOutOfMapRemoved();
        testSleepsWithoutJitter();
        testWakesWhenGroundRemoved();
        testNoPhantomBounceNearFloor();
        testHugeSpeedDoesNotFreeze();
        testIsSettled();
        testEveryBodySettlesOnHills();
        testWedgedBodySettles();
        testNeverEntersThinSpikes();
        testNeverEntersRealTerrain();
        testTerrainGivesNoEnergy();
        testWedgedBodyHasNoSpeed();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST TERRAINCOLLISION PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    // --- supporto ---------------------------------------------------

    /** Corpo di prova: entity con i componenti che i test leggono. */
    record Body(Entity e, TransformComponent t, VelocityComponent v, BounceComponent b) {
        double x() {
            return this.t.vPosition.getX();
        }

        double y() {
            return this.t.vPosition.getY();
        }
    }

    static void fill(TerrainMask m, int x0, int y0, int x1, int y1, byte nType) {
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) m.set(x, y, nType);
    }

    static TerrainMask floor() {
        TerrainMask m = new TerrainMask(W, H);
        fill(m, 0, FLOOR, W, H, TerrainMask.DIRT);
        return m;
    }

    static World world(TerrainMask m, PhysicsSettings s) {
        return world(m, s, new PhysicsEvents());
    }

    static World world(TerrainMask m, PhysicsSettings s, PhysicsEvents mEvents) {
        World w = new World();
        w.registerSystem(mEvents);
        w.registerSystem(new MotionSystem(s, () -> 0.0));
        w.registerSystem(new TerrainCollisionSystem(m, s, mEvents));
        return w;
    }

    static PhysicsSettings settings(double fGravity, int nMaxSubsteps) {
        PhysicsSettings d = PhysicsSettings.defaults();
        return new PhysicsSettings(fGravity, d.rayCount(), nMaxSubsteps, d.sleepSpeed(), d.sleepSteps(),
                d.bounceMinSpeed(), d.friction(), d.windAcceleration(), d.debugSpawnCount());
    }

    static Body body(World w, double x, double y, double vx, double vy, double r,
                     double fBounciness, double fFriction, int nMaxBounces, Component... mExtra) {
        Entity e = w.createEntity();
        TransformComponent t = new TransformComponent(new Vector2D(x, y), 0, 1);
        VelocityComponent v = new VelocityComponent(vx, vy);
        BounceComponent b = new BounceComponent(fBounciness, fFriction, nMaxBounces);
        w.addComponent(e, t);
        w.addComponent(e, v);
        w.addComponent(e, b);
        w.addComponent(e, new CircleColliderComponent(r));
        w.addComponent(e, new GravityComponent(1));
        for (Component c : mExtra) w.addComponent(e, c);
        return new Body(e, t, v, b);
    }

    static void run(World w, double fSeconds, Runnable mEachStep) {
        for (int i = 0; i < Math.round(fSeconds / DT); i++) {
            w.update(DT);
            if (mEachStep != null) mEachStep.run();
        }
    }

    static void near(double fExpected, double fActual, double fTolerance, String mWhat) {
        LogTest.assertTrue(Math.abs(fExpected - fActual) <= fTolerance, mWhat + ": atteso " + fExpected + ", ottenuto " + fActual);
    }

    // --- test -------------------------------------------------------

    private static void testFallsAndRestsOnFloor() {
        World w = world(floor(), PhysicsSettings.defaults());
        Body b = body(w, 200, 100, 0, 0, 6, 0.3, 0.2, -1);
        run(w, 5, null);
        near(244, b.y(), 1.0, "appoggiata al pavimento");
        LogTest.assertTrue(b.v().vVelocity.length() < 30, "quasi ferma: " + b.v().vVelocity.length());
    }

    private static void testNoTunnelingThinWall() {
        TerrainMask m = floor();
        fill(m, 300, 0, 302, FLOOR, TerrainMask.DIRT);
        World w = world(m, settings(0, 256));
        Body b = body(w, 100, 200, 20000, 0, 4, 0.35, 0.2, -1);
        run(w, 2, () -> LogTest.assertTrue(b.x() < 300, "muro sottile attraversato: x=" + b.x()));
    }

    private static void testMaxBouncesRemovesDebris() {
        World w = world(floor(), PhysicsSettings.defaults());
        Body b = body(w, 200, 94, 0, 0, 6, 0.8, 0, 3);
        int[] mMax = {0};
        run(w, 5, () -> {
            if (w.isAlive(b.e())) mMax[0] = Math.max(mMax[0], b.b().nBounces);
        });
        LogTest.assertEquals(2, mMax[0], "rimbalzi osservati da vivo");
        LogTest.assertTrue(!w.isAlive(b.e()), "rimosso al terzo rimbalzo");
    }

    private static void testFrictionSlowsSliding() {
        // Corsa larga: senza attrito la sfera percorre 400 px.
        TerrainMask m = new TerrainMask(2000, H);
        fill(m, 0, FLOOR, 2000, H, TerrainMask.DIRT);
        World w = world(m, PhysicsSettings.defaults());
        Body mRough = body(w, 100, 244, 200, 0, 6, 0, 0.5, -1), mIce = body(w, 100, 244, 200, 0, 6, 0, 0, -1);
        run(w, 2, null);
        LogTest.assertTrue(Math.abs(mRough.v().vVelocity.getX()) < 20, "attrito frena: " + mRough.v().vVelocity.getX());
        LogTest.assertTrue(mIce.v().vVelocity.getX() > 150, "senza attrito scivola: " + mIce.v().vVelocity.getX());
    }

    /** Attrito di Coulomb: spazio di arresto v^2 / (2 mu g), uguale a ogni frequenza di aggiornamento. */
    private static void testSlideDistanceIndependentOfStep() {
        TerrainMask m = new TerrainMask(2000, H);
        fill(m, 0, FLOOR, 2000, H, TerrainMask.DIRT);
        double fExpected = 700.0 * 700.0 / (2.0 * 0.6 * 900.0);
        for (int nUps : new int[]{60, 120, 240}) {
            World w = world(m, PhysicsSettings.defaults());
            Body b = body(w, 100, 239, 700, 0, 11, 0.35, 1, -1);
            for (int i = 0; i < 3 * nUps; i++) w.update(1.0 / nUps);
            near(fExpected, b.x() - 100, fExpected * 0.1, "spazio di arresto a " + nUps + " UPS");
        }
    }

    /** Con attrito 0.6 (circa 31 gradi) un pendio dolce trattiene il corpo, uno ripido lo fa scivolare via. */
    private static void testSlopes() {
        for (int nDegrees : new int[]{15, 50}) {
            double fSlope = Math.tan(Math.toRadians(nDegrees));
            TerrainMask m = new TerrainMask(1000, 1400);
            for (int x = 0; x < 1000; x++) fill(m, x, (int) (100 + x * fSlope), x + 1, 1400, TerrainMask.DIRT);
            World w = world(m, PhysicsSettings.defaults());
            SleepComponent mSleep = new SleepComponent();
            double r = 11, x0 = 100;
            Body b = body(w, x0, 100 + x0 * fSlope - r / Math.cos(Math.toRadians(nDegrees)) - 1, 0, 0, r, 0.35, 1, -1, mSleep);
            run(w, 1.5, null);
            if (nDegrees == 15) {
                LogTest.assertTrue(mSleep.bAsleep && b.x() - x0 < 15, "pendio dolce: fermo, spostato di " + (b.x() - x0));
            } else {
                LogTest.assertTrue(b.x() - x0 > 100, "pendio ripido: scivola, spostato di " + (b.x() - x0));
            }
        }
    }

    private static void testSlidesAlongFloor() {
        World w = world(floor(), PhysicsSettings.defaults());
        Body b = body(w, 100, 244, 200, 0, 6, 0, 0, -1);
        run(w, 1, null);
        LogTest.assertTrue(b.x() > 250, "avanza davvero: x=" + b.x());
        near(244, b.y(), 1.5, "resta sul pavimento");
    }

    private static void testFastBounceKeepsMoving() {
        TerrainMask m = new TerrainMask(W, H);
        fill(m, 300, 0, W, H, TerrainMask.DIRT);
        World w = world(m, settings(0, 256));
        Body b = body(w, 280, 150, 6000, 0, 6, 1, 0, -1);
        w.update(DT);
        LogTest.assertTrue(b.v().vVelocity.getX() < 0, "rimbalzata");
        LogTest.assertTrue(b.x() < 275, "il resto dello step e' percorso all'indietro: x=" + b.x());
    }

    private static void testBordersKeepBodyInside() {
        TerrainMask m = floor();
        fill(m, 0, 0, W, 8, TerrainMask.BEDROCK);
        fill(m, 0, 0, 8, H, TerrainMask.BEDROCK);
        fill(m, W - 8, 0, W, H, TerrainMask.BEDROCK);
        World w = world(m, PhysicsSettings.defaults());
        Random r = new Random(2);
        List<Body> mBodies = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            double a = r.nextDouble() * 2 * Math.PI;
            mBodies.add(body(w, 200, 150, 1500 * Math.cos(a), 1500 * Math.sin(a), 11, 0.35, 0.25, -1));
        }
        run(w, 5, () -> {
            for (Body b : mBodies) {
                LogTest.assertTrue(w.isAlive(b.e()) && b.x() >= 8 && b.x() <= W - 8 && b.y() >= 8 && b.y() < FLOOR,
                        "corpo uscito: " + b.x() + ", " + b.y());
            }
        });
    }

    private static void testSpawnInsideSolidGetsOut() {
        TerrainMask m = floor();
        World w = world(m, PhysicsSettings.defaults());
        Body b = body(w, 200, 253, 0, 0, 6, 0.3, 0.2, -1);
        run(w, 30 * DT, null);
        LogTest.assertTrue(b.y() <= 244.5, "uscita dal solido: y=" + b.y());
        near(0, penetration(m, b.x(), b.y(), 6), 1e-6, "non piu' compenetrata");
    }

    private static void testNonFiniteBodyRemoved() {
        World w = world(floor(), PhysicsSettings.defaults());
        Body mNan = body(w, 100, 100, Double.NaN, 0, 6, 0.3, 0.2, -1);
        Body mInf = body(w, 100, 100, 0, Double.POSITIVE_INFINITY, 6, 0.3, 0.2, -1);
        Body mFlat = body(w, 150, 100, 0, 0, 0, 0.3, 0.2, -1);
        Body mGood = body(w, 200, 100, 0, 0, 6, 0.3, 0.2, -1);
        w.update(DT);
        LogTest.assertTrue(!w.isAlive(mNan.e()) && !w.isAlive(mInf.e()) && !w.isAlive(mFlat.e()), "corpi non validi rimossi");
        LogTest.assertTrue(w.isAlive(mGood.e()) && mGood.y() > 100, "gli altri proseguono");
    }

    private static void testSubstepCap() {
        World w = world(new TerrainMask(W, H), settings(0, 4));
        Body b = body(w, 20, 150, 1e6, 0, 6, 0.3, 0.2, -1);
        w.update(DT);
        LogTest.assertTrue(Double.isFinite(b.x()) && Double.isFinite(b.y()), "posizione finita");
    }

    private static void testSleepsWithoutJitter() {
        World w = world(floor(), PhysicsSettings.defaults());
        SleepComponent mSleep = new SleepComponent();
        Body b = body(w, 200, 100, 0, 0, 6, 0.3, 0.2, -1, mSleep);
        run(w, 5, null);
        LogTest.assertTrue(mSleep.bAsleep, "addormentata");
        double x = b.x(), y = b.y();
        run(w, 2, () -> LogTest.assertTrue(b.x() == x && b.y() == y, "immobile da addormentata"));
    }

    private static void testWakesWhenGroundRemoved() {
        TerrainMask m = floor();
        World w = world(m, PhysicsSettings.defaults());
        SleepComponent mSleep = new SleepComponent();
        Body b = body(w, 200, 244, 0, 0, 6, 0.3, 0.2, -1, mSleep);
        run(w, 2, null);
        LogTest.assertTrue(mSleep.bAsleep, "addormentata prima dello scavo");
        m.carveCircle(200, 255, 30);
        run(w, 2 * DT, null);
        LogTest.assertTrue(!mSleep.bAsleep, "svegliata entro 2 step");
        run(w, 1, null);
        LogTest.assertTrue(b.y() > 250, "caduta nel cratere: y=" + b.y());
    }

    private static void testIsSettled() {
        TerrainMask m = floor();
        fill(m, 0, 0, 20, H, TerrainMask.DIRT);
        fill(m, 380, 0, W, H, TerrainMask.DIRT);
        World w = world(m, PhysicsSettings.defaults());
        LogTest.assertTrue(PhysicsQueries.isSettled(w), "mondo vuoto assestato");
        Random r = new Random(1);
        for (int i = 0; i < 10; i++) {
            body(w, 50 + r.nextDouble() * 300, 20 + r.nextDouble() * 80, 0, 0, 3 + r.nextDouble() * 5, 0.35, 0.25, -1, new SleepComponent());
        }
        LogTest.assertTrue(!PhysicsQueries.isSettled(w), "in caduta: non assestato");
        LogTest.assertEquals(10, PhysicsQueries.awakeCount(w), "tutte sveglie");
        run(w, 15, null);
        LogTest.assertTrue(PhysicsQueries.isSettled(w), "assestato entro 15 s");
        LogTest.assertEquals(0, PhysicsQueries.awakeCount(w), "nessuna sveglia");
        body(w, 200, 100, 0, 0, 5, 0.3, 0.2, -1);
        LogTest.assertTrue(!PhysicsQueries.isSettled(w), "corpo senza Sleep: mai assestato");
    }

    /** Un corpo che non si addormenta mai bloccherebbe il turno: raggi qualsiasi, terreno ondulato, rimbalzi vivaci. */
    private static void testEveryBodySettlesOnHills() {
        for (double fBounciness : new double[]{0.0, 0.35, 0.8}) {
            TerrainMask m = new TerrainMask(W, H);
            for (int x = 0; x < W; x++) {
                int nTop = x < 20 || x >= 380 ? 0 : (int) (220 + 25 * Math.sin(x * 0.05));
                fill(m, x, nTop, x + 1, H, TerrainMask.DIRT);
            }
            World w = world(m, PhysicsSettings.defaults());
            Random r = new Random(5);
            for (int i = 0; i < 200; i++) {
                body(w, 50 + r.nextDouble() * 300, 20 + r.nextDouble() * 80, 0, 0, 2 + r.nextDouble() * 10, fBounciness, 0.25, -1, new SleepComponent());
            }
            run(w, 15, null);
            LogTest.assertEquals(0, PhysicsQueries.awakeCount(w), "corpi svegli dopo 15 s con rimbalzo " + fBounciness);
        }
    }

    /** Volo parallelo al suolo, vicino ma senza toccarlo: la velocita' non deve cambiare. */
    private static void testNoPhantomBounceNearFloor() {
        TerrainMask m = new TerrainMask(2000, H);
        fill(m, 0, FLOOR, 2000, H, TerrainMask.DIRT);
        double[][] mCases = {{11, 1000, 3}, {11, 1500, 1.5}, {11, 700, 1.5}, {6, 1400, 1.9}};
        for (double[] c : mCases) {
            World w = world(m, settings(0, 256));
            Body b = body(w, 100, FLOOR - c[0] - c[2], c[1], 0, c[0], 0.35, 0.25, -1);
            run(w, 1, null);
            near(c[1], b.v().vVelocity.getX(), 1e-6, "vx invariata, raggio " + c[0]);
            near(0, b.v().vVelocity.getY(), 1e-6, "vy invariata, raggio " + c[0]);
            near(100 + c[1], b.x(), 1e-3, "distanza percorsa, raggio " + c[0]);
        }
    }

    private static void testHugeSpeedDoesNotFreeze() {
        for (double v : new double[]{1e6, 1e9, 1e12}) {
            World w = world(new TerrainMask(3840, 1080), settings(0, 256));
            Body b = body(w, 200, 150, v, 0, 6, 0.3, 0.2, -1);
            long nStart = System.nanoTime();
            for (int i = 0; i < 5; i++) w.update(DT);
            double fMs = (System.nanoTime() - nStart) / 1e6;
            LogTest.assertTrue(fMs < 100, "5 step a " + v + " px/s: " + fMs + " ms");
            LogTest.assertTrue(b.x() >= 0 && b.x() <= 3840, "resta in mappa: x=" + b.x());
        }
    }

    /** Fessure reali tra parete e roccia in cui il corpo oscillava per sempre di poco piu' di 1 px. */
    private static void testWedgedBodySettles() {
        MapSettings s = MapSettings.from(ConfigLoader.load(Path.of("non-esiste", "map.properties")));
        for (long nSeed : new long[]{7, 32}) {
            World w = world(TerrainGenerator.generate(3840, 1080, nSeed, s), PhysicsSettings.defaults());
            Random r = new Random(nSeed);
            for (int i = 0; i < 150; i++) {
                double x = 50 + r.nextDouble() * 3700, fRadius = 3 + r.nextDouble() * 8, vx = (r.nextDouble() - 0.5) * 2000;
                body(w, x, 30, vx, 0, fRadius, 0.35, 1, -1, new SleepComponent());
            }
            run(w, 12, null);
            LogTest.assertEquals(0, PhysicsQueries.awakeCount(w), "corpi mai fermi, mappa " + nSeed);
        }
    }

    /** Quanto il cerchio entra nella roccia, misurato su ogni cella (0 = non entra). */
    static double penetration(TerrainMask m, double x, double y, double r) {
        double fNearest = r;
        for (int j = (int) Math.floor(y - r); j <= y + r; j++) {
            for (int i = (int) Math.floor(x - r); i <= x + r; i++) {
                if (!m.isSolid(i, j)) continue;
                double dx = Math.max(0, Math.max(i - x, x - (i + 1))), dy = Math.max(0, Math.max(j - y, y - (j + 1)));
                fNearest = Math.min(fNearest, Math.hypot(dx, dy));
            }
        }
        return r - fNearest;
    }

    /** Punte larghe 1-4 px: con i soli raggi passavano tra uno e l'altro ed entravano fin quasi al centro. */
    private static void testNeverEntersThinSpikes() {
        for (double r : new double[]{2.5, 6, 11}) {
            for (int nWidth = 1; nWidth <= 4; nWidth++) {
                for (double fOffset = -0.95 * r; fOffset <= 0.95 * r; fOffset += 0.37) {
                    TerrainMask m = floor();
                    fill(m, 200, 150, 200 + nWidth, FLOOR, TerrainMask.DIRT);
                    World w = world(m, PhysicsSettings.defaults());
                    Body b = body(w, 200 + nWidth / 2.0 + fOffset, 60, 0, 0, r, 0.35, 1, -1, new SleepComponent());
                    String mCase = "punta " + nWidth + " px, raggio " + r + ", scarto " + fOffset;
                    run(w, 4, () -> near(0, penetration(m, b.x(), b.y(), r), 1e-6, mCase));
                }
            }
        }
    }

    /** Scorrere attorno alle sporgenze non deve regalare quota: si misura in px di altezza equivalente. */
    private static void testTerrainGivesNoEnergy() {
        double g = PhysicsSettings.defaults().gravity();
        TerrainMask m = TerrainGenerator.generate(3840, 1080, 1, MapSettings.from(ConfigLoader.load(Path.of("non-esiste", "map.properties"))));
        Random mRandom = new Random(1);
        for (int i = 0; i < 60; i++) m.carveCircle(mRandom.nextInt(3840), 300 + mRandom.nextInt(600), 20 + mRandom.nextInt(40));
        World w = world(m, PhysicsSettings.defaults());
        Entity[] mBodies = new Entity[150];
        double[] fLast = new double[mBodies.length], fGained = new double[mBodies.length];
        for (int i = 0; i < mBodies.length; i++) {
            mBodies[i] = game.Bodies.dummy(w, 200 + mRandom.nextDouble() * 3400, 40);
            w.getComponent(mBodies[i], VelocityComponent.class).vVelocity.set(mRandom.nextGaussian() * 500, 0);
            fLast[i] = energy(w, mBodies[i], g);
        }
        for (int s = 0; s < 20 / DT; s++) {
            w.update(DT);
            for (int i = 0; i < mBodies.length; i++) {
                if (!w.isAlive(mBodies[i])) continue;
                double e = energy(w, mBodies[i], g);
                if (e - fLast[i] > 0.05) fGained[i] += e - fLast[i];
                fLast[i] = e;
            }
        }
        for (int i = 0; i < mBodies.length; i++) LogTest.assertTrue(fGained[i] < 10, "corpo " + i + ": quota regalata " + fGained[i]);
    }

    /** Tra due pareti piu' strette del corpo: resta fermo, e fermo deve essere anche in velocita'. */
    private static void testWedgedBodyHasNoSpeed() {
        for (int nGap = 15; nGap <= 21; nGap++) {
            TerrainMask m = new TerrainMask(W, H);
            fill(m, 0, 150, 200, H, TerrainMask.DIRT);
            fill(m, 200 + nGap, 150, W, H, TerrainMask.DIRT);
            World w = world(m, PhysicsSettings.defaults());
            Body b = body(w, 200 + nGap / 2.0, 100, 0, 0, 11, 0, 0, -1);
            run(w, 2, null);
            LogTest.assertTrue(b.y() < 152, "fessura " + nGap + ": incastrato, y=" + b.y());
            double v = w.getComponent(b.e(), VelocityComponent.class).vVelocity.length();
            LogTest.assertTrue(v < 20, "fessura " + nGap + ": velocita' accumulata " + v);
        }
    }

    private static double energy(World w, Entity e, double g) {
        double v = w.getComponent(e, VelocityComponent.class).vVelocity.length();
        return v * v / 2 / g - w.getComponent(e, TransformComponent.class).vPosition.getY();
    }

    private static void testNeverEntersRealTerrain() {
        MapSettings s = MapSettings.from(ConfigLoader.load(Path.of("non-esiste", "map.properties")));
        for (long nSeed = 0; nSeed < 3; nSeed++) {
            TerrainMask m = TerrainGenerator.generate(3840, 1080, nSeed, s);
            Random r = new Random(nSeed);
            for (int i = 0; i < 60; i++) m.carveCircle(300 + r.nextDouble() * 3200, 400 + r.nextDouble() * 500, 20 + r.nextDouble() * 25);
            World w = world(m, PhysicsSettings.defaults());
            List<Body> mBodies = new ArrayList<>();
            List<Double> mRadii = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                double fRadius = 2 + r.nextDouble() * 9;
                mBodies.add(body(w, 200 + r.nextDouble() * 3400, 60, r.nextGaussian() * 500, r.nextGaussian() * 300, fRadius, 0.35, 1, -1, new SleepComponent()));
                mRadii.add(fRadius);
            }
            String mMap = "mappa " + nSeed;
            run(w, 15, () -> {
                for (int i = 0; i < mBodies.size(); i++) {
                    Body b = mBodies.get(i);
                    if (w.isAlive(b.e())) near(0, penetration(m, b.x(), b.y(), mRadii.get(i)), 1e-6, mMap + ", corpo " + i);
                }
            });
            LogTest.assertEquals(0, PhysicsQueries.awakeCount(w), mMap + ": corpi mai fermi");
        }
    }

    private static void testFallsOutOfMapRemoved() {
        World w = world(new TerrainMask(W, H), PhysicsSettings.defaults());
        Body b = body(w, 200, 100, 0, 0, 6, 0.3, 0.2, -1);
        run(w, 3, null);
        LogTest.assertTrue(!w.isAlive(b.e()), "rimossa sotto la mappa");
    }
}
