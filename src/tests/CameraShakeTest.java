package tests;

import graphics.renderer2d.CameraShake;

import java.util.Random;

/** Test del tremolio della camera: limiti, decadimento, casi limite. */
public class CameraShakeTest {

    private static final double DT = 1.0 / 120.0;

    public static void runAllTests() {
        testBoundsAndDecay();
        testStrengthIsClamped();
        testDisabled();
        System.out.println("TUTTI I TEST CAMERASHAKE PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testBoundsAndDecay() {
        CameraShake c = new CameraShake(12, new Random(1));
        c.add(1);
        double fLargest = 0;
        for (int i = 0; i < 20; i++) {
            c.update(DT);
            fLargest = Math.max(fLargest, Math.max(Math.abs(c.offsetX()), Math.abs(c.offsetY())));
        }
        LogTest.assertTrue(fLargest > 1 && fLargest <= 12, "scossa entro il massimo: " + fLargest);
        for (int i = 0; i < 52; i++) c.update(DT);
        LogTest.assertTrue(c.offsetX() == 0.0 && c.offsetY() == 0.0, "ferma dopo 0.6 s");
    }

    private static void testStrengthIsClamped() {
        CameraShake a = new CameraShake(12, new Random(1)), b = new CameraShake(12, new Random(1));
        a.add(1);
        b.add(5);
        b.add(Double.NaN);
        for (int i = 0; i < 10; i++) {
            a.update(DT);
            b.update(DT);
            LogTest.assertEquals(a.offsetX(), b.offsetX(), "add(5) come add(1)");
        }
    }

    private static void testDisabled() {
        CameraShake c = new CameraShake(0, new Random(1));
        c.add(1);
        c.update(DT);
        LogTest.assertTrue(c.offsetX() == 0.0 && c.offsetY() == 0.0, "massimo 0: spenta");
    }
}
