package tests;

import effects.HitEffects;
import effects.ParticleSystem;
import effects.ParticleSystem.Kind;
import water.WaterSurface;

/** Test headless delle particelle di un colpo che centra un personaggio. */
public class HitEffectsTest {

    public static void runAllTests() throws Exception {
        testParticles();
        testUnderwater();
        testInvalid();
        System.out.println("TUTTI I TEST HITEFFECTS PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static ParticleSystem emit(double x, double y) throws Exception {
        WaterSurface w = new WaterSurface(800, 500, WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\n"), 1.0 / 120.0);
        ParticleSystem p = new ParticleSystem(200, 1);
        HitEffects.emit(p, w, x, y, 1, 0);
        return p;
    }

    private static void testParticles() throws Exception {
        ParticleSystem p = emit(300, 100);
        LogTest.assertEquals(1, p.count(Kind.FLASH), "un lampo");
        LogTest.assertEquals(1, p.count(Kind.GLOW), "un alone");
        LogTest.assertEquals(10, p.count(Kind.SPARK), "scintille");
        LogTest.assertTrue(p.count(Kind.HAZE) >= 4 && p.count(Kind.HAZE) <= 5, "sbuffi: " + p.count(Kind.HAZE));
        LogTest.assertEquals(p.count(Kind.HAZE) + 12, p.count(), "nient'altro");
    }

    private static void testUnderwater() throws Exception {
        ParticleSystem p = emit(300, 560);
        LogTest.assertTrue(p.count(Kind.BUBBLE) > 0, "bolle");
        LogTest.assertEquals(p.count(Kind.BUBBLE), p.count(), "solo bolle");
    }

    private static void testInvalid() throws Exception {
        LogTest.assertEquals(0, emit(Double.NaN, 100).count(), "coordinate non valide");
    }
}
