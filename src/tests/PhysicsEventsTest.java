package tests;

import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.SleepComponent;
import ecs.components.VelocityComponent;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsEvents.Cause;
import ecs.systems.PhysicsEvents.Event;
import ecs.systems.PhysicsEvents.Impact;
import ecs.systems.PhysicsEvents.Removed;
import game.Bodies;
import terrain.TerrainMask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Test headless degli eventi della fisica: urti e corpi rimossi. */
public class PhysicsEventsTest {

    private static final double DT = TerrainCollisionTest.DT;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testImpactOnLanding();
        testGentleTouchIsReported();
        testRestingBodyIsSilent();
        testOneStepOnly();
        testOutOfMap();
        testInvalidBody();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST PHYSICSEVENTS PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Eventi di tutti gli step. */
    private static List<Event> collect(World w, PhysicsEvents ev, double fSeconds) {
        List<Event> mAll = new ArrayList<>();
        TerrainCollisionTest.run(w, fSeconds, () -> mAll.addAll(ev.all()));
        return mAll;
    }

    private static void testImpactOnLanding() {
        PhysicsEvents ev = new PhysicsEvents();
        World w = TerrainCollisionTest.world(TerrainCollisionTest.floor(), PhysicsSettings.defaults(), ev);
        Entity e = Bodies.dummy(w, 200, 100);
        List<Event> mAll = collect(w, ev, 2);
        Impact i = (Impact) mAll.getFirst();
        LogTest.assertEquals(e, i.entity(), "chi ha urtato");
        // Caduta di 139 px: v = sqrt(2 g h).
        TerrainCollisionTest.near(Math.sqrt(2 * 900 * 139), i.speed(), 10, "velocita' d'urto");
        TerrainCollisionTest.near(200, i.x(), 0.5, "punto x");
        TerrainCollisionTest.near(250, i.y(), 0.5, "punto sul pavimento");
        TerrainCollisionTest.near(-1, i.ny(), 1e-6, "normale verso l'alto");
    }

    /** Anche un contatto lento va segnalato: una granata esplode al primo tocco. */
    private static void testGentleTouchIsReported() {
        PhysicsEvents ev = new PhysicsEvents();
        World w = TerrainCollisionTest.world(TerrainCollisionTest.floor(), PhysicsSettings.defaults(), ev);
        Bodies.dummy(w, 200, 238.9);
        LogTest.assertTrue(!collect(w, ev, 0.1).isEmpty(), "tocco a bassa velocita'");
    }

    private static void testRestingBodyIsSilent() {
        PhysicsEvents ev = new PhysicsEvents();
        World w = TerrainCollisionTest.world(TerrainCollisionTest.floor(), PhysicsSettings.defaults(), ev);
        Entity e = Bodies.dummy(w, 200, 200);
        collect(w, ev, 5);
        LogTest.assertTrue(w.getComponent(e, SleepComponent.class).bAsleep, "addormentato");
        LogTest.assertEquals(0, collect(w, ev, 1).size(), "nessun evento da fermo");
    }

    private static void testOneStepOnly() {
        PhysicsEvents ev = new PhysicsEvents();
        World w = TerrainCollisionTest.world(new TerrainMask(400, 300), PhysicsSettings.defaults(), ev);
        Bodies.dummy(w, 200, 320);
        w.update(DT);
        LogTest.assertEquals(1, ev.all().size(), "evento disponibile dopo lo step");
        w.update(DT);
        LogTest.assertEquals(0, ev.all().size(), "sparito allo step seguente");
    }

    /** Sotto la mappa si cade; di lato e in alto non ci si arriva, quindi chi vi e' creato viene tolto subito. */
    private static void testOutOfMap() {
        for (double[] p : new double[][]{{-50, 100}, {450, 100}, {200, -60}, {200, 320}}) {
            PhysicsEvents ev = new PhysicsEvents();
            World w = TerrainCollisionTest.world(new TerrainMask(400, 300), PhysicsSettings.defaults(), ev);
            Entity e = Bodies.dummy(w, p[0], p[1]);
            w.update(DT);
            LogTest.assertTrue(!w.isAlive(e), "rimosso da " + p[0] + ", " + p[1]);
            Removed r = (Removed) ev.all().getFirst();
            LogTest.assertEquals(e, r.entity(), "chi e' stato rimosso");
            LogTest.assertEquals(Cause.OUT_OF_MAP, r.cause(), "motivo");
        }
    }

    private static void testInvalidBody() {
        PhysicsEvents ev = new PhysicsEvents();
        World w = TerrainCollisionTest.world(TerrainCollisionTest.floor(), PhysicsSettings.defaults(), ev);
        Entity e = Bodies.dummy(w, 200, 100);
        w.getComponent(e, VelocityComponent.class).vVelocity.set(Double.NaN, 0);
        w.update(DT);
        LogTest.assertEquals(Cause.INVALID, ((Removed) ev.all().getFirst()).cause(), "motivo");
    }
}
