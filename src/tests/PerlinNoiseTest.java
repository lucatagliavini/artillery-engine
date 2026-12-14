package tests;

import math.noise.PerlinNoise;

import java.util.Random;

/** Test headless del rumore di Perlin: determinismo, range, reticolo, continuita'. */
public class PerlinNoiseTest {

    public static void runAllTests() {
        testDeterministic();
        testSeedsDiffer();
        testRange();
        testLatticeZero();
        testContinuity();
        System.out.println("TUTTI I TEST PERLINNOISE PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testDeterministic() {
        PerlinNoise mA = new PerlinNoise(42), mB = new PerlinNoise(42);
        Random mRnd = new Random(1);
        for (int i = 0; i < 1000; i++) {
            double fX = mRnd.nextDouble() * 500 - 250, fY = mRnd.nextDouble() * 500 - 250;
            LogTest.assertTrue(mA.noise1(fX) == mB.noise1(fX), "noise1 deterministico");
            LogTest.assertTrue(mA.noise2(fX, fY) == mB.noise2(fX, fY), "noise2 deterministico");
        }
    }

    private static void testSeedsDiffer() {
        PerlinNoise mA = new PerlinNoise(1), mB = new PerlinNoise(2);
        boolean bDiffer = false;
        for (int i = 0; i < 100; i++) {
            double fX = i * 0.37 + 0.13;
            if (mA.noise2(fX, fX * 0.5) != mB.noise2(fX, fX * 0.5)) bDiffer = true;
        }
        LogTest.assertTrue(bDiffer, "seed diversi -> rumore diverso");
    }

    private static void testRange() {
        PerlinNoise mNoise = new PerlinNoise(7);
        Random mRnd = new Random(2);
        for (int i = 0; i < 100_000; i++) {
            double fX = mRnd.nextDouble() * 2000 - 1000, fY = mRnd.nextDouble() * 2000 - 1000;
            assertInRange(mNoise.noise1(fX), "noise1");
            assertInRange(mNoise.noise2(fX, fY), "noise2");
            assertInRange(mNoise.fbm1(fX, 5, 0.5), "fbm1");
            assertInRange(mNoise.fbm2(fX, fY, 3, 0.5), "fbm2");
        }
    }

    private static void testLatticeZero() {
        PerlinNoise mNoise = new PerlinNoise(3);
        for (int k = -20; k <= 20; k++) {
            LogTest.assertTrue(mNoise.noise1(k) == 0.0, "noise1 nullo sul reticolo");
            for (int j = -5; j <= 5; j++) {
                LogTest.assertTrue(mNoise.noise2(k, j) == 0.0, "noise2 nullo sul reticolo");
            }
        }
    }

    private static void testContinuity() {
        PerlinNoise mNoise = new PerlinNoise(9);
        Random mRnd = new Random(3);
        for (int i = 0; i < 1000; i++) {
            double fX = mRnd.nextDouble() * 1000 - 500;
            LogTest.assertTrue(Math.abs(mNoise.noise1(fX + 1e-4) - mNoise.noise1(fX)) < 1e-2, "noise1 continuo");
        }
    }

    private static void assertInRange(double fValue, String mWhat) {
        LogTest.assertTrue(fValue >= -1.0 && fValue <= 1.0, mWhat + " fuori da [-1,1]: " + fValue);
    }
}
