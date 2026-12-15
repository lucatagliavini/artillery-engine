package tests;

import core.config.PhysicsSettings;
import ecs.Entity;
import ecs.World;
import ecs.components.GravityComponent;
import ecs.components.LifetimeComponent;
import ecs.components.MassComponent;
import ecs.components.SleepComponent;
import ecs.components.VelocityComponent;
import ecs.components.WindAffectedComponent;
import ecs.systems.LifetimeSystem;
import ecs.systems.MotionSystem;

/** Test headless di gravita', vento, sonno e vita limitata. */
public class MotionSystemTest {

    private static final double DT = 1.0 / 120.0;

    public static void runAllTests() {
        testGravityScale();
        testWindOnlyWhenAffected();
        testSleepingNotIntegrated();
        testLifetimeRemoves();
        testMassRejectsBadValues();
        System.out.println("TUTTI I TEST MOTIONSYSTEM PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static World world(double fWind) {
        World w = new World();
        w.registerSystem(new MotionSystem(PhysicsSettings.defaults(), () -> fWind));
        w.registerSystem(new LifetimeSystem());
        return w;
    }

    private static void run(World w, int nSteps) {
        for (int i = 0; i < nSteps; i++) w.update(DT);
    }

    private static void near(double fExpected, double fActual, String mWhat) {
        LogTest.assertTrue(Math.abs(fExpected - fActual) < 1e-6, mWhat + ": atteso " + fExpected + ", ottenuto " + fActual);
    }

    private static VelocityComponent body(World w, ecs.Component... mComponents) {
        Entity e = w.createEntity();
        VelocityComponent v = new VelocityComponent(0, 0);
        w.addComponent(e, v);
        for (ecs.Component c : mComponents) w.addComponent(e, c);
        return v;
    }

    private static void testGravityScale() {
        World w = world(0);
        VelocityComponent vFull = body(w, new GravityComponent(1)), vHalf = body(w, new GravityComponent(0.5)), vNone = body(w);
        run(w, 120);
        near(900, vFull.vVelocity.getY(), "gravita' piena");
        near(450, vHalf.vVelocity.getY(), "gravita' dimezzata");
        near(0, vNone.vVelocity.getY(), "senza gravita'");
    }

    private static void testWindOnlyWhenAffected() {
        World w = world(0.5);
        VelocityComponent vLight = body(w, new WindAffectedComponent(1)), vHeavy = body(w);
        run(w, 120);
        near(30, vLight.vVelocity.getX(), "spinto dal vento");
        near(0, vHeavy.vVelocity.getX(), "indifferente al vento");
    }

    private static void testSleepingNotIntegrated() {
        World w = world(1);
        SleepComponent mSleep = new SleepComponent();
        mSleep.bAsleep = true;
        VelocityComponent v = body(w, new GravityComponent(1), new WindAffectedComponent(1), mSleep);
        run(w, 60);
        near(0, v.vVelocity.length(), "addormentato fermo");
    }

    private static void testLifetimeRemoves() {
        World w = world(0);
        Entity a = w.createEntity(), b = w.createEntity(), c = w.createEntity();
        w.addComponent(a, new LifetimeComponent(0.5));
        w.addComponent(b, new LifetimeComponent(0.5));
        w.addComponent(c, new LifetimeComponent(9));
        run(w, 48);
        LogTest.assertTrue(w.isAlive(a) && w.isAlive(b), "vive a 0.4 s");
        run(w, 13);
        LogTest.assertTrue(!w.isAlive(a) && !w.isAlive(b), "entrambe distrutte entro 0.51 s");
        LogTest.assertTrue(w.isAlive(c), "l'altra resta viva");
    }

    private static void testMassRejectsBadValues() {
        for (double fMass : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            try {
                new MassComponent(fMass);
            } catch (IllegalArgumentException expected) {
                continue;
            }
            throw new AssertionError("massa non valida accettata: " + fMass);
        }
    }
}
