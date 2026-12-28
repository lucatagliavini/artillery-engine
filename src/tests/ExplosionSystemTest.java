package tests;

import core.config.ExplosionSettings;
import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.DebrisComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.ExplosionSystem.Explosion;
import ecs.systems.LifetimeSystem;
import ecs.systems.MotionSystem;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsQueries;
import ecs.systems.TerrainCollisionSystem;
import game.Bodies;
import math.Vector2D;
import terrain.TerrainMask;

import java.util.Map;
import java.util.Random;
import java.util.function.ObjIntConsumer;

/** Test headless delle esplosioni: cratere, spinta a raggera, detriti, casi limite. */
public class ExplosionSystemTest {

    private static final double DT = TerrainCollisionTest.DT;
    private static final double PUSH = 2800.0;
    private static final int W = 800, H = 400, FLOOR = 300;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testSpeedFalloff();
        testRadialPush();
        testGroundedBodyIsLifted();
        testOutsideBlastUntouched();
        testBodyAtCentreGoesUp();
        testBadExplosionIgnored();
        testManyExplosionsClamped();
        testAbsurdPushStaysFinite();
        testChainedExplosionWaitsNextStep();
        testDebrisOnlyWhenCarved();
        testThrownDummyStaysInMapAndSettles();
        testDeterministic();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST EXPLOSIONSYSTEM PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static ExplosionSettings settings(double fLift, int nDebris) {
        ExplosionSettings d = ExplosionSettings.defaults();
        return new ExplosionSettings(d.push(), d.blastFactor(), fLift, d.maxSpeed(), nDebris, d.shake(), d.hitStop(), d.smolderPoints(), d.smolderTime());
    }

    private static final class Scene {
        final TerrainMask m = new TerrainMask(W, H);
        final World w = new World();
        final ExplosionSystem x;

        Scene(double fGravity, double fLift, int nDebris, ObjIntConsumer<Explosion> mOnExplosion) {
            TerrainCollisionTest.fill(this.m, 0, FLOOR, W, H, TerrainMask.DIRT);
            PhysicsEvents mEvents = new PhysicsEvents();
            PhysicsSettings ps = TerrainCollisionTest.settings(fGravity, 256);
            this.x = new ExplosionSystem(this.m, settings(fLift, nDebris), new Random(7), () -> 0xFF884422, mOnExplosion, mEvents);
            this.w.registerSystem(new MotionSystem(ps, () -> 0.0));
            this.w.registerSystem(mEvents);
            this.w.registerSystem(new TerrainCollisionSystem(this.m, ps, mEvents));
            this.w.registerSystem(this.x);
            this.w.registerSystem(new LifetimeSystem());
        }

        Scene() {
            this(900, 0.35, 0, (e, n) -> { });
        }

        Vector2D pos(Entity e) {
            return this.w.getComponent(e, TransformComponent.class).vPosition;
        }

        Vector2D vel(Entity e) {
            return this.w.getComponent(e, VelocityComponent.class).vVelocity;
        }

        SleepComponent sleep(Entity e) {
            return this.w.getComponent(e, SleepComponent.class);
        }
    }

    private static void near(double fExpected, double fActual, String mWhat) {
        TerrainCollisionTest.near(fExpected, fActual, 1e-6, mWhat);
    }

    private static void testSpeedFalloff() {
        near(700, ExplosionSystem.speedFor(0, 100, PUSH, 4), "a ridosso");
        near(350, ExplosionSystem.speedFor(50, 100, PUSH, 4), "a meta'");
        near(0, ExplosionSystem.speedFor(100, 100, PUSH, 4), "sul bordo");
        near(0, ExplosionSystem.speedFor(150, 100, PUSH, 4), "oltre il bordo");
        near(350, ExplosionSystem.speedFor(0, 100, PUSH, 8), "massa doppia, meta' velocita'");
    }

    private static void testRadialPush() {
        Scene s = new Scene(0, 0, 0, (e, n) -> { });
        double[][] mDirs = {{1, 0}, {-1, 0}, {0, -1}, {0, 1}};
        Entity[] mBodies = new Entity[4];
        for (int i = 0; i < 4; i++) {
            mBodies[i] = Bodies.sphere(s.w, 400 + 50 * mDirs[i][0], 150 + 50 * mDirs[i][1], 1, 0xFFFFFFFF);
        }
        // Spinta piccola: la massa di una sfera da 1 px e' 0.033, con 2800 vincerebbe il limite di velocita'.
        s.x.explode(400, 150, 40, 10, "prova");
        s.w.update(DT);
        double fSpeed = ExplosionSystem.speedFor(49, 100, 10, 4.0 / 121.0);
        for (int i = 0; i < 4; i++) {
            near(fSpeed * mDirs[i][0], s.vel(mBodies[i]).getX(), "vx corpo " + i);
            near(fSpeed * mDirs[i][1], s.vel(mBodies[i]).getY(), "vy corpo " + i);
        }
    }

    private static void testGroundedBodyIsLifted() {
        Scene s = new Scene();
        Entity e = Bodies.dummy(s.w, 440, 289);
        TerrainCollisionTest.run(s.w, 1, null);
        LogTest.assertTrue(s.sleep(e).bAsleep, "addormentato prima");
        s.x.explode(400, 295, 40, PUSH);
        s.w.update(DT);
        LogTest.assertTrue(!s.sleep(e).bAsleep, "svegliato");
        LogTest.assertTrue(s.vel(e).getX() > 0 && s.vel(e).getY() < 0, "spinto via e verso l'alto");
        double[] mTop = {1e9};
        TerrainCollisionTest.run(s.w, 0.3, () -> mTop[0] = Math.min(mTop[0], s.pos(e).getY()));
        LogTest.assertTrue(mTop[0] < 270, "vola: y minima " + mTop[0]);
    }

    private static void testOutsideBlastUntouched() {
        Scene s = new Scene();
        Entity e = Bodies.dummy(s.w, 512, 289);
        TerrainCollisionTest.run(s.w, 1, null);
        LogTest.assertTrue(s.sleep(e).bAsleep, "addormentato prima");
        // Stessa quota del corpo: distanza dal bordo 101 px, raggio d'urto 100.
        s.x.explode(400, s.pos(e).getY(), 40, PUSH);
        s.w.update(DT);
        LogTest.assertTrue(s.sleep(e).bAsleep, "resta addormentato");
        near(0, s.vel(e).length(), "velocita' invariata");
    }

    private static void testBodyAtCentreGoesUp() {
        Scene s = new Scene(0, 0.35, 0, (e, n) -> { });
        Entity e = Bodies.dummy(s.w, 400, 150);
        s.x.explode(400, 150, 40, PUSH);
        s.w.update(DT);
        near(0, s.vel(e).getX(), "nessuna deriva");
        near(-700, s.vel(e).getY(), "verso l'alto");
    }

    private static void testBadExplosionIgnored() {
        Scene s = new Scene();
        long nHash = s.m.hash();
        LogTest.assertTrue(!s.x.explode(Double.NaN, 0, 40, PUSH), "NaN");
        LogTest.assertTrue(!s.x.explode(400, 300, Double.POSITIVE_INFINITY, PUSH), "raggio infinito");
        LogTest.assertTrue(!s.x.explode(400, 300, 0, PUSH), "raggio 0");
        LogTest.assertTrue(!s.x.explode(400, 300, -5, PUSH), "raggio negativo");
        LogTest.assertTrue(!s.x.explode(400, 300, 40, -1), "spinta negativa");
        s.w.update(DT);
        LogTest.assertEquals(nHash, s.m.hash(), "terreno intatto");
        LogTest.assertTrue(s.x.explode(-50, -50, 40, PUSH), "fuori mappa accettata");
        s.w.update(DT);
        LogTest.assertEquals(nHash, s.m.hash(), "fuori mappa: terreno intatto");
    }

    private static void testManyExplosionsClamped() {
        Scene s = new Scene();
        Entity e = Bodies.dummy(s.w, 420, 200);
        for (int i = 0; i < 50; i++) s.x.explode(400, 200, 40, PUSH);
        s.w.update(DT);
        double v = s.vel(e).length();
        LogTest.assertTrue(v > 1000 && v <= 1500 + 1e-6, "velocita' limitata: " + v);
    }

    private static void testAbsurdPushStaysFinite() {
        Scene s = new Scene();
        Entity e = Bodies.debris(s.w, 420, 200, 0, 0, 2, 5, 0);
        s.x.explode(400, 200, 40, 1e308);
        s.w.update(DT);
        LogTest.assertTrue(s.vel(e).length() > 1000 && s.vel(e).length() <= 1500 + 1e-6, "velocita' limitata: " + s.vel(e).length());
    }

    private static void testChainedExplosionWaitsNextStep() {
        int[] mCount = {0};
        ExplosionSystem[] mSystem = new ExplosionSystem[1];
        Scene s = new Scene(900, 0.35, 0, (e, n) -> {
            mCount[0]++;
            mSystem[0].explode(e.x(), e.y(), e.radius(), e.push());
        });
        mSystem[0] = s.x;
        s.x.explode(400, 200, 40, PUSH);
        s.w.update(DT);
        LogTest.assertEquals(1, mCount[0], "una sola nello step");
        s.w.update(DT);
        LogTest.assertEquals(2, mCount[0], "la successiva allo step dopo");
    }

    private static int debrisCount(World w) {
        int[] n = {0};
        w.each(DebrisComponent.class, (e, d) -> n[0]++);
        return n[0];
    }

    private static void testDebrisOnlyWhenCarved() {
        int[] mRemoved = {-1};
        Scene mGround = new Scene(900, 0.35, 14, (e, n) -> mRemoved[0] = n);
        int nBefore = mGround.m.solidCount();
        mGround.x.explode(400, 300, 40, PUSH);
        mGround.w.update(DT);
        LogTest.assertEquals(14, debrisCount(mGround.w), "detriti dal terreno");
        LogTest.assertEquals(nBefore - mGround.m.solidCount(), mRemoved[0], "celle rimosse comunicate");
        Scene mAir = new Scene(900, 0.35, 14, (e, n) -> mRemoved[0] = n);
        mAir.x.explode(400, 100, 40, PUSH);
        mAir.w.update(DT);
        LogTest.assertEquals(0, debrisCount(mAir.w), "nessun detrito in aria");
        LogTest.assertEquals(0, mRemoved[0], "in aria nessuna cella");
    }

    private static void testThrownDummyStaysInMapAndSettles() {
        Scene s = new Scene();
        TerrainCollisionTest.fill(s.m, 0, 0, 8, H, TerrainMask.BEDROCK);
        TerrainCollisionTest.fill(s.m, W - 8, 0, W, H, TerrainMask.BEDROCK);
        TerrainCollisionTest.fill(s.m, 0, 0, W, 8, TerrainMask.BEDROCK);
        Entity e = Bodies.dummy(s.w, 40, 289);
        s.x.explode(60, 295, 40, PUSH);
        TerrainCollisionTest.run(s.w, 20, () -> LogTest.assertTrue(s.w.isAlive(e) && s.pos(e).getX() >= 8, "resta in mappa"));
        LogTest.assertTrue(PhysicsQueries.isSettled(s.w), "assestato");
    }

    private static void testDeterministic() {
        double[][] mEnd = new double[2][];
        for (int k = 0; k < 2; k++) {
            Scene s = new Scene(900, 0.35, 14, (e, n) -> { });
            Entity e = Bodies.dummy(s.w, 440, 289);
            s.x.explode(400, 295, 40, PUSH);
            TerrainCollisionTest.run(s.w, 1, null);
            double[] mSum = {s.pos(e).getX(), s.pos(e).getY(), 0};
            s.w.view(DebrisComponent.class, TransformComponent.class).forEach((d, c, t) -> mSum[2] = mSum[2] * 31 + t.vPosition.getX() + t.vPosition.getY());
            mEnd[k] = mSum;
        }
        LogTest.assertTrue(mEnd[0][2] != 0, "detriti ancora presenti");
        LogTest.assertTrue(java.util.Arrays.equals(mEnd[0], mEnd[1]), "stesso seed, stesso risultato");
    }
}
