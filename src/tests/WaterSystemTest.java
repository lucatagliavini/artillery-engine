package tests;

import core.config.PhysicsSettings;
import core.config.WaterSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CircleColliderComponent;
import ecs.components.GravityComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.components.WaterBodyComponent;
import ecs.systems.MotionSystem;
import ecs.systems.PhysicsQueries;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsEvents.Cause;
import ecs.systems.PhysicsEvents.Removed;
import ecs.systems.TerrainCollisionSystem;
import ecs.systems.WaterSystem;
import effects.ParticleSystem;
import effects.ParticleSystem.Kind;
import math.Vector2D;
import terrain.TerrainMask;
import water.WaterSurface;

import java.util.Map;

/** Test headless dei corpi in acqua: splash, galleggiamento, affondamento e rimozione. */
public class WaterSystemTest {

    private static final double DT = 1.0 / 120.0;
    private static final double REST = 500.0;

    public static void runAllTests() throws Exception {
        testSplashOnEntryOnce();
        testSinksSlowerThanFreeFall();
        testRemovedAfterSinkTime();
        testSinkingIsReported();
        testNoSplashWhenEnteringUpwards();
        testSleepingBodyStillSinks();
        testBodyOnShoreSurvivesWaves();
        testWaterAndParticlesStepped();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST WATERSYSTEM PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    /** Mondo con fisica completa, acqua a y=500 e pavimento a y=700. */
    private static final class Scene {
        final World w = new World();
        final ParticleSystem particles = new ParticleSystem(2000, 1);
        final WaterSurface water;
        final WaterSystem system;
        final PhysicsEvents events = new PhysicsEvents();
        final TerrainMask mask = new TerrainMask(1280, 720);

        Scene(String mOverrides) throws Exception {
            WaterSettings ws = WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\n" + mOverrides);
            Log.configure(LogLevel.OFF, Map.of(), null);
            PhysicsSettings ps = PhysicsSettings.defaults();
            TerrainMask m = this.mask;
            TerrainCollisionTest.fill(m, 0, 700, 1280, 720, TerrainMask.DIRT);
            this.water = new WaterSurface(1280, REST, ws, DT);
            this.system = new WaterSystem(this.water, this.particles, m, ws, ps, this.events);
            this.w.registerSystem(this.events);
            this.w.registerSystem(new MotionSystem(ps, () -> 0.0));
            this.w.registerSystem(new TerrainCollisionSystem(m, ps, this.events));
            this.w.registerSystem(this.system);
        }

        Entity ball(double fY, double fVy, boolean bWater) {
            Entity e = this.w.createEntity();
            this.w.addComponent(e, new TransformComponent(new Vector2D(640, fY), 0, 1));
            this.w.addComponent(e, new VelocityComponent(0, fVy));
            this.w.addComponent(e, new CircleColliderComponent(6));
            this.w.addComponent(e, new GravityComponent(1));
            this.w.addComponent(e, new SleepComponent());
            if (bWater) this.w.addComponent(e, new WaterBodyComponent());
            return e;
        }

        void run(double fSeconds) {
            for (int i = 0; i < Math.round(fSeconds / DT); i++) this.w.update(DT);
        }

        double y(Entity e) {
            return this.w.getComponent(e, TransformComponent.class).vPosition.getY();
        }

        /** Avanza finche' il corpo entra in acqua. */
        void runUntilSubmerged(Entity e) {
            for (int i = 0; i < 1200; i++) {
                this.w.update(DT);
                if (this.w.getComponent(e, WaterBodyComponent.class).bSubmerged) return;
            }
            throw new AssertionError("il corpo non e' mai entrato in acqua");
        }
    }

    private static void testSplashOnEntryOnce() throws Exception {
        Scene s = new Scene("");
        Entity e = s.ball(400, 300, true);
        LogTest.assertEquals(0.0, s.water.energy(), "acqua ferma prima dell'ingresso");
        s.runUntilSubmerged(e);
        LogTest.assertTrue(s.water.energy() > 0, "l'ingresso muove la superficie");
        LogTest.assertTrue(s.particles.count(Kind.DROP) > 0, "l'ingresso genera gocce");
        s.run(2);
        LogTest.assertEquals(1, s.system.splashCount(), "un solo splash");
    }

    private static void testSinksSlowerThanFreeFall() throws Exception {
        Scene s = new Scene("");
        Entity e = s.ball(490, 300, true);
        s.runUntilSubmerged(e);
        double y0 = s.y(e), fV0 = s.w.getComponent(e, VelocityComponent.class).vVelocity.getY();
        s.run(0.5);
        double fFree = fV0 * 0.5 + 0.5 * 900 * 0.25;
        double fSunk = s.y(e) - y0;
        LogTest.assertTrue(fSunk > 0 && fSunk < 0.5 * fFree, "discesa frenata: " + fSunk + " contro " + fFree);
    }

    private static void testRemovedAfterSinkTime() throws Exception {
        Scene s = new Scene("water.sinkTime=1.0\n");
        Entity e = s.ball(490, 300, true);
        s.runUntilSubmerged(e);
        s.run(0.9);
        LogTest.assertTrue(s.w.isAlive(e), "viva a 0.9 s");
        s.run(0.15);
        LogTest.assertTrue(!s.w.isAlive(e), "rimossa entro 1.05 s");
        LogTest.assertTrue(PhysicsQueries.isSettled(s.w), "mondo assestato dopo la rimozione");
    }

    private static void testSinkingIsReported() throws Exception {
        Scene s = new Scene("water.sinkTime=1\n");
        Entity e = s.ball(450, 0, true);
        for (int i = 0; i < 1200 && s.w.isAlive(e); i++) s.w.update(DT);
        Removed r = (Removed) s.events.all().getLast();
        LogTest.assertEquals(e, r.entity(), "chi e' affondato");
        LogTest.assertEquals(Cause.SUNK, r.cause(), "motivo");
        LogTest.assertTrue(r.y() > REST, "punto sott'acqua");
    }

    private static void testNoSplashWhenEnteringUpwards() throws Exception {
        Scene s = new Scene("");
        Entity e = s.ball(650, -200, true);
        s.run(0.5);
        LogTest.assertTrue(s.w.getComponent(e, WaterBodyComponent.class).bSubmerged, "sott'acqua");
        LogTest.assertEquals(0, s.system.splashCount(), "nessuno splash in salita");
        LogTest.assertEquals(0, s.particles.count(Kind.DROP), "nessuna goccia");
    }

    private static void testSleepingBodyStillSinks() throws Exception {
        Scene s = new Scene("water.sinkTime=2.0\n");
        Entity e = s.ball(694, 0, true);
        s.run(1);
        LogTest.assertTrue(s.w.getComponent(e, SleepComponent.class).bAsleep, "addormentata sul fondo");
        LogTest.assertEquals(0.0, s.w.getComponent(e, VelocityComponent.class).vVelocity.length(), "ferma: la spinta non si accumula");
        s.run(1.1);
        LogTest.assertTrue(!s.w.isAlive(e), "rimossa anche da addormentata");
    }

    /** Le onde di sottofondo bagnano chi sta sulla riva: non e' affondato e non deve sparire. */
    private static void testBodyOnShoreSurvivesWaves() throws Exception {
        for (double fAbove : new double[]{1, 3, 6}) {
            Scene s = new Scene("");
            TerrainCollisionTest.fill(s.mask, 500, (int) (REST - fAbove + 6), 800, 720, TerrainMask.DIRT);
            Entity e = s.ball(REST - fAbove, 0, true);
            s.run(60);
            LogTest.assertTrue(s.w.isAlive(e), "vivo dopo 60 s a " + fAbove + " px sopra il livello");
        }
    }

    private static void testWaterAndParticlesStepped() throws Exception {
        Scene s = new Scene("");
        s.water.impulse(640, 200, 30);
        s.particles.emit(Kind.DROP, 640, 100, 0, 0, 2);
        double fBefore = s.water.energy();
        s.w.update(DT);
        LogTest.assertTrue(s.water.energy() != fBefore, "l'acqua evolve");
        LogTest.assertTrue(s.particles.y(0) > 100, "le particelle cadono");
    }
}
