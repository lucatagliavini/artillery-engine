package tests;

import core.config.DamageRules.Zone;
import ecs.Entity;
import ecs.World;
import ecs.systems.PhysicsEvents.Hurt;
import graphics.hud.DamageNumbers;

/** Durata e distanza dei numeri dei danni (senza disegnarli). */
public class DamageNumbersTest {

    public static void runAllTests() {
        testLifetime();
        testStacked();
        System.out.println("TUTTI I TEST DAMAGENUMBERS PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testLifetime() {
        DamageNumbers n = new DamageNumbers();
        n.add(new Hurt(new World().createEntity(), 100, 200, 25, Zone.BODY, 0));
        n.step(0.95);
        LogTest.assertEquals(1, n.count(), "ancora visibile");
        LogTest.assertTrue(n.yOffset(0) > 10, "sale");
        n.step(0.1);
        LogTest.assertEquals(0, n.count(), "sparito dopo 1 s");
    }

    private static void testStacked() {
        World w = new World();
        Entity a = w.createEntity(), b = w.createEntity();
        DamageNumbers n = new DamageNumbers();
        for (int i = 0; i < 3; i++) n.add(new Hurt(a, 100, 200, 10, null, 0));
        n.add(new Hurt(b, 300, 200, 10, null, 0));
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < 2; i++) LogTest.assertTrue(n.yOffset(i) - n.yOffset(i + 1) >= 18 - 1e-9, "distanziati: " + n.yOffset(i) + ", " + n.yOffset(i + 1));
            TerrainCollisionTest.near(n.yOffset(2), n.yOffset(3), 1e-9, "un altro personaggio non conta");
            n.step(0.3);
        }
        // Un numero gia' salito abbastanza non viene spostato.
        DamageNumbers m = new DamageNumbers();
        m.add(new Hurt(a, 100, 200, 10, null, 0));
        m.step(0.9);
        double f = m.yOffset(0);
        m.add(new Hurt(a, 100, 200, 10, null, 0));
        TerrainCollisionTest.near(Math.max(f, 18), m.yOffset(0), 1e-9, "solo se serve");
    }
}
