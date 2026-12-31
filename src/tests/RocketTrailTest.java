package tests;

import ecs.World;
import effects.ParticleSystem;
import effects.ParticleSystem.Kind;
import effects.RocketTrail;
import game.Bodies;
import game.weapon.WeaponCategory;
import game.weapon.WeaponParams;
import water.WaterSurface;

/** Test headless di fiamma e fumo dietro ai razzi. */
public class RocketTrailTest {

    private static final double DT = 1.0 / 120.0;

    public static void runAllTests() throws Exception {
        testFlameAndSmokeBehind();
        testOnlyWithTrail();
        testNothingUnderwater();
        System.out.println("TUTTI I TEST ROCKETTRAIL PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    /** Scia di un colpo fermo in (400, y) che punta verso (vx, vy), dopo un quarto di secondo. */
    private static ParticleSystem trail(boolean bTrail, double y, double vx, double vy) throws Exception {
        World w = new World();
        Bodies.projectile(w, 400, y, vx, vy, WeaponSystemTest.weapon("razzo", WeaponCategory.ESPLOSIVO, -1, 40, 2800,
                new WeaponParams.Thrown(900, 1.2, false, 0.35, bTrail)), null, false);
        ParticleSystem p = new ParticleSystem(2000, 1);
        WaterSurface s = new WaterSurface(800, 500, WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\n"), DT);
        RocketTrail t = new RocketTrail();
        for (int i = 0; i < 30; i++) t.step(DT, w, p, s);
        return p;
    }

    private static void testFlameAndSmokeBehind() throws Exception {
        ParticleSystem p = trail(true, 200, 800, 0);
        LogTest.assertTrue(p.count(Kind.FIRE) > 5 && p.count(Kind.SMOKE) > 5, "fiamma e fumo");
        for (int i = 0; i < p.count(); i++) LogTest.assertTrue(p.x(i) < 400, "dietro a chi va a destra: " + p.x(i));
        p = trail(true, 200, 0, 800);
        for (int i = 0; i < p.count(); i++) LogTest.assertTrue(p.y(i) < 200, "sopra a chi scende: " + p.y(i));
    }

    private static void testOnlyWithTrail() throws Exception {
        LogTest.assertEquals(0, trail(false, 200, 800, 0).count(), "la granata non ha scia");
    }

    private static void testNothingUnderwater() throws Exception {
        LogTest.assertEquals(0, trail(true, 560, 800, 0).count(), "sott'acqua si spegne");
    }
}
